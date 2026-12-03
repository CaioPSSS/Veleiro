// =========================================================================================
// CÓDIGO VELEIRO RC v15.0 - PROTOCOLO SINCRONIZADO + WDT SAFE BOOT + NAVIGATOR'S SWEEP
// =========================================================================================
// Hardware: Arduino Pro Mini / Nano (ATmega328P)
// Rádio: HC-12 nos pinos 0 (RX) e 1 (TX) via Hardware Serial (9600 bps)
// LEDs: Vermelho (2), Verde (3), Branco (4)
// Bateria: LiPo 2S no pino A0 (Divisor 100k/10k + cap 100nF recomendado)
// Servos: Leme (D9), Vela MG996R (D10)
// =========================================================================================

#include <Servo.h>
#include <math.h>
#include <avr/wdt.h>
#include <avr/io.h>

// ===============================
// PROTEÇÃO CONTRA BOOTLOOP DE WATCHDOG (.init3)
// ===============================
uint8_t mcusr_mirror __attribute__ ((section (".noinit")));

void get_mcusr(void) __attribute__((naked)) __attribute__((section(".init3")));
void get_mcusr(void) {
  mcusr_mirror = MCUSR;
  MCUSR = 0;
  wdt_disable();
}

// ===============================
// PINS
// ===============================
const int pinoBateria   = A0;
const int pinoServoLeme = 9;
const int pinoServoVela = 10;

const int pinoLedR      = 2; // Bombordo (Esquerda)
const int pinoLedG      = 3; // Estibordo (Direita)
const int pinoLedW      = 4; // Alcançado (Popa)

// ===============================
// PROTOCOLO HC-12
// Comando TX->Barco (5 bytes): [0xC0, Leme(0-255), Vela(0-255), Flags, Checksum]
//   Flags bit 0 (0x01): LEDs ON/OFF no modo 0
//   Flags bit 1 (0x02): Solicitação sincronizada de telemetria
// Telemetria Barco->TX (4 bytes): [0xC1, StatusHex, BatByte, Checksum]
// ===============================
const byte headerComando    = 0xC0;
const byte headerStatus     = 0xC1;
const byte flagLedMask      = 0x01;
const byte flagReqTelMask   = 0x02;

byte estadoRecepcao = 0;
byte tempLeme = 128;
byte tempVela = 0;
byte tempFlags = 0;
byte statusHex = 0x00;

unsigned long tempoUltimoByteSerial = 0;
const unsigned long timeoutSerial = 50; // Timeout de 50ms contra pacotes truncados

// Telemetria half-duplex sincronizada + fallback autônomo
bool telemetriaAgendada = false;
unsigned long tempoEnvioTelemetria = 0;
const unsigned long atrasoTurnaroundMs = 6; // 6ms após RX completo para o TX voltar para escuta

bool resetPorWatchdog = false;
bool failsafeOcorreu = false;
byte contadorCmdJanela = 0;

// ===============================
// GESTÃO DE BATERIA (CALIBRAÇÃO FINA + MÉDIA APARADA + FILTRO EMA)
// ===============================
const float tensaoRefInterna  = 1.100; // Ajuste fino (1.00..1.20V) aferível com multímetro
const float fatorDivisor      = 11.0;  // (100k + 10k) / 10k
const float voltExcelente     = 7.6;
const float voltAlerta        = 7.4;
const float voltCritica       = 7.1;
const float voltPerigo        = 7.0;
const float alphaEMA          = 0.30;  // Coeficiente do filtro exponencial

float leituras[5];
int indiceLeitura = 0;
float voltagemMedia = 7.4;

unsigned long tempoAtual = 0;
unsigned long tempoAnteriorBateria = 0;
const unsigned long intervaloBateria = 500; // 500ms x 5 amostras = atualização EMA a cada 2.5s

unsigned long ultimoPing = 0;
const unsigned long intervaloPingFallback = 5000; // Fallback autônomo se app não pedir telemetria

unsigned long ultimoSweep = 0;
const unsigned long intervaloSweep = 5000; // Ciclo visual do Navigator's Sweep a cada 5s

// ===============================
// VARIÁVEIS DO "NAVIGATOR'S SWEEP"
// ===============================
bool LedOn = false; // Controle manual das luzes no Modo 0
int modoLed = 0;    // 0: Normal, 1: Sweep, 2: Sweep Duplo, 3: Pulso, 4: Strobe
unsigned long tempoAnimacaoLed = 0;

// ===============================
// SERVOS & LOOKUP TABLE
// ===============================
Servo servoLeme;
Servo servoVela;

int byteLeme = 128; // Centro exato (0..255 -> 128 = 90 deg)
int byteVela = 0;   // Totalmente solta

const int limiteSupVela = 135;
const int limiteInfVela = 45;
float cosInicioVela, cosFimVela;
byte tabelaVela[256]; // Tabela pré-calculada em RAM para eliminar FPU no loop

const int limiteSupLeme = 125;
const int limiteInfLeme = 55;

const int intervaloPasso = 12; // 12ms por passo (~83 Hz)
unsigned long tempoUltimoPassoServo = 0;

const int passoLeme = 2; // Resposta ágil na direção
const int passoVela = 1; // Movimento suave para proteger cabos e retranca

int anguloFisicoLeme = 90; // Centro geométrico sem tranco inicial
int byteFisicoVela = 0;
int offSetLeme = 10;

// ===============================
// FAILSAFE
// ===============================
unsigned long tempoUltimoComando = 0;
const unsigned long intervaloFailsafe = 5000;
bool failsafeAtivo = true;

// ===============================
// SETUP
// ===============================
void setup() {
  resetPorWatchdog = ((mcusr_mirror & _BV(WDRF)) != 0);

  delay(50); // Estabilização rápida do rail 5V/6V dos conversores Buck

  Serial.begin(9600);
  while (Serial.available()) Serial.read();

  analogReference(INTERNAL);

  // Cold-start de bateria: leitura imediata descartando settling inicial do bandgap/ADC
  analogRead(pinoBateria);
  delay(15);
  int leituraInicial = analogRead(pinoBateria);
  voltagemMedia = (leituraInicial * tensaoRefInterna / 1023.0) * fatorDivisor;
  for (int i = 0; i < 5; i++) {
    leituras[i] = voltagemMedia;
  }
  indiceLeitura = 0;

  pinMode(pinoLedR, OUTPUT);
  pinMode(pinoLedG, OUTPUT);
  pinMode(pinoLedW, OUTPUT);

  digitalWrite(pinoLedR, LOW);
  digitalWrite(pinoLedG, LOW);
  digitalWrite(pinoLedW, LOW);

  // Pré-computa a tabela trigonométrica da vela ANTES de habilitar os servos
  cosInicioVela = cos(limiteInfVela * PI / 180.0);
  cosFimVela    = cos(limiteSupVela * PI / 180.0);
  for (int i = 0; i < 256; i++) {
    float progresso = (float)i / 255.0;
    float valorCos = cosInicioVela + (progresso * (cosFimVela - cosInicioVela));
    tabelaVela[i] = (byte)(acos(constrain(valorCos, -1.0, 1.0)) * (180.0 / PI));
  }

  // Pré-carrega posições seguras antes do attach() para eliminar tranco no boot
  servoLeme.write(anguloFisicoLeme + offSetLeme);
  servoVela.write(tabelaVela[byteFisicoVela]);
  servoLeme.attach(pinoServoLeme);
  servoVela.attach(pinoServoVela);

  tempoAtual = millis();
  tempoUltimoComando = tempoAtual;
  ultimoPing = tempoAtual;
  ultimoSweep = tempoAtual;
  tempoAnteriorBateria = tempoAtual;

  // Watchdog Timer ativado com 2 segundos de timeout
  wdt_enable(WDTO_2S);
}

// ===============================
// LOOP PRINCIPAL
// ===============================
void loop() {
  wdt_reset();

  tempoAtual = millis();

  // 1. LEITURA DA BATERIA (500ms por amostra, média aparada + EMA a cada 5 amostras sem descarte)
  if (tempoAtual - tempoAnteriorBateria >= intervaloBateria) {
    tempoAnteriorBateria = tempoAtual;
    int leituraBruta = analogRead(pinoBateria);
    float voltagem = (leituraBruta * tensaoRefInterna / 1023.0) * fatorDivisor;

    leituras[indiceLeitura++] = voltagem;
    if (indiceLeitura >= 5) {
      processarBateria();
    }
  }

  // 2. RECEPÇÃO HC-12 (PROTOCOLO 5 BYTES COM TIMEOUT E RE-SYNC)
  receberComandos();

  // 3. TELEMETRIA HALF-DUPLEX SINCRONIZADA + FALLBACK AUTÔNOMO
  if (telemetriaAgendada && (long)(tempoAtual - tempoEnvioTelemetria) >= 0) {
    telemetriaAgendada = false;
    enviarStatus();
    ultimoPing = tempoAtual;
  } else if (!telemetriaAgendada &&
             (tempoAtual - ultimoPing >= intervaloPingFallback) &&
             (tempoAtual - tempoUltimoByteSerial > 25)) {
    enviarStatus();
    ultimoPing = tempoAtual;
  }

  // 4. ANIMAÇÃO NAVIGATOR'S SWEEP (A CADA 5 SEGUNDOS)
  if (tempoAtual - ultimoSweep >= intervaloSweep) {
    iniciarAnimacaoBateria();
    ultimoSweep = tempoAtual;
  }

  // 5. FAILSAFE DE RÁDIO (5 SEGUNDOS)
  if ((tempoAtual - tempoUltimoComando) >= intervaloFailsafe) {
    if (!failsafeAtivo) {
      byteLeme = 128; // Centraliza leme
      byteVela = 0;   // Solta escota totalmente
      LedOn = true;   // Liga luzes para localização visual
      failsafeAtivo = true;
      failsafeOcorreu = true;
    }
  }

  atualizarServos();
  atualizarLeds();
}

// ===============================
// PROCESSAMENTO DE BATERIA (ORDENAÇÃO + MÉDIA APARADA + FILTRO EMA)
// ===============================
void processarBateria() {
  for (int i = 0; i < 4; i++) {
    for (int j = 0; j < 4 - i; j++) {
      if (leituras[j] > leituras[j + 1]) {
        float t = leituras[j];
        leituras[j] = leituras[j + 1];
        leituras[j + 1] = t;
      }
    }
  }
  float mediaAparada = (leituras[1] + leituras[2] + leituras[3]) / 3.0;
  voltagemMedia = (alphaEMA * mediaAparada) + ((1.0 - alphaEMA) * voltagemMedia);
  indiceLeitura = 0;

  if (voltagemMedia < voltPerigo) modoLed = 4; // Strobe contínuo se < 7.0V
}

// ===============================
// ENVIO DE STATUS (0xC1, StatusHex, BatByte, Checksum)
// ===============================
void enviarStatus() {
  float batNorm = (voltagemMedia - 6.5) / (8.4 - 6.5);
  byte batByte = (byte)(constrain(batNorm, 0.0, 1.0) * 255.0 + 0.5);

  byte flags = 0x00;
  if (voltagemMedia < voltCritica) flags |= 0x01;
  if (voltagemMedia < voltPerigo)  flags |= 0x02;
  if (resetPorWatchdog)            flags |= 0x04;
  if (failsafeOcorreu)             flags |= 0x08;

  byte qualidadeUplink = (contadorCmdJanela > 15) ? 15 : contadorCmdJanela;
  statusHex = (byte)((qualidadeUplink << 4) | (flags & 0x0F));
  contadorCmdJanela = 0;

  byte checksum = (byte)(headerStatus + statusHex + batByte);

  Serial.write(headerStatus);
  Serial.write(statusHex);
  Serial.write(batByte);
  Serial.write(checksum);
}

// ===============================
// LÓGICA DO NAVIGATOR'S SWEEP
// ===============================
void iniciarAnimacaoBateria() {
  tempoAnimacaoLed = tempoAtual;

  if (voltagemMedia >= voltExcelente) modoLed = 1;
  else if (voltagemMedia >= voltAlerta) modoLed = 2;
  else if (voltagemMedia >= voltCritica) modoLed = 3;
  else modoLed = 4;
}

void atualizarLeds() {
  if (modoLed == 4) {
    bool state = ((tempoAtual / 100) % 2) != 0;
    digitalWrite(pinoLedR, state);
    digitalWrite(pinoLedG, state);
    digitalWrite(pinoLedW, state);
    return;
  }

  if (modoLed == 0) {
    int val = LedOn ? HIGH : LOW;
    digitalWrite(pinoLedR, val);
    digitalWrite(pinoLedG, val);
    digitalWrite(pinoLedW, val);
    return;
  }

  unsigned long delta = tempoAtual - tempoAnimacaoLed;

  switch (modoLed) {
    case 1: // Sweep Simples
      if (delta < 150) { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW); digitalWrite(pinoLedG, LOW); }
      else if (delta < 300) { digitalWrite(pinoLedR, LOW); digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 450) { digitalWrite(pinoLedR, LOW); digitalWrite(pinoLedW, LOW); digitalWrite(pinoLedG, HIGH); }
      else { modoLed = 0; }
      break;

    case 2: // Sweep Duplo
      if (delta < 100) { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW); digitalWrite(pinoLedG, LOW); }
      else if (delta < 200) { digitalWrite(pinoLedR, LOW); digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 300) { digitalWrite(pinoLedR, LOW); digitalWrite(pinoLedW, LOW); digitalWrite(pinoLedG, HIGH); }
      else if (delta < 400) { digitalWrite(pinoLedR, LOW); digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 500) { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW); digitalWrite(pinoLedG, LOW); }
      else { modoLed = 0; }
      break;

    case 3: // Triple Pulse
      {
        int pulse = (delta / 200) % 2;
        if (delta < 1200) {
          digitalWrite(pinoLedR, pulse);
          digitalWrite(pinoLedG, pulse);
          digitalWrite(pinoLedW, pulse);
        } else {
          modoLed = 0;
        }
      }
      break;
  }
}

// ===============================
// RECEPÇÃO DE COMANDOS (5 BYTES COM TIMEOUT E RE-SYNC)
// ===============================
void receberComandos() {
  if (estadoRecepcao > 0 && (tempoAtual - tempoUltimoByteSerial > timeoutSerial)) {
    estadoRecepcao = 0;
  }

  while (Serial.available()) {
    byte dado = Serial.read();
    tempoUltimoByteSerial = millis();

    switch (estadoRecepcao) {
      case 0:
        if (dado == headerComando) estadoRecepcao = 1;
        break;
      case 1:
        tempLeme = dado;
        estadoRecepcao = 2;
        break;
      case 2:
        tempVela = dado;
        estadoRecepcao = 3;
        break;
      case 3:
        tempFlags = dado;
        estadoRecepcao = 4;
        break;
      case 4:
        if (dado == (byte)(headerComando + tempLeme + tempVela + tempFlags)) {
          byteLeme = tempLeme;
          byteVela = tempVela;
          LedOn = (tempFlags & flagLedMask) != 0;

          if (contadorCmdJanela < 255) contadorCmdJanela++;

          if ((tempFlags & flagReqTelMask) != 0) {
            telemetriaAgendada = true;
            tempoEnvioTelemetria = tempoAtual + atrasoTurnaroundMs;
          }

          tempoUltimoComando = tempoAtual;
          failsafeAtivo = false;
          estadoRecepcao = 0;
        } else {
          estadoRecepcao = (dado == headerComando) ? 1 : 0;
        }
        break;
    }
  }
}

// ===============================
// ATUALIZAÇÃO DOS SERVOS (LOOKUP TABLE + CENTRO SIMÉTRICO EM 128)
// ===============================
void atualizarServos() {
  if (tempoAtual - tempoUltimoPassoServo >= intervaloPasso) {
    tempoUltimoPassoServo = tempoAtual;

    // Atualização da vela com passo suave
    if (byteFisicoVela < byteVela) {
      byteFisicoVela = min(byteFisicoVela + passoVela, byteVela);
    } else if (byteFisicoVela > byteVela) {
      byteFisicoVela = max(byteFisicoVela - passoVela, byteVela);
    }
    servoVela.write(tabelaVela[byteFisicoVela]);

    // Mapeamento simétrico com arredondamento (byteLeme=128 -> 90 deg exato)
    int anguloRealLeme = limiteInfLeme + (((long)byteLeme * (limiteSupLeme - limiteInfLeme)) + 127) / 255;
    if (anguloFisicoLeme < anguloRealLeme) {
      anguloFisicoLeme = min(anguloFisicoLeme + passoLeme, anguloRealLeme);
    } else if (anguloFisicoLeme > anguloRealLeme) {
      anguloFisicoLeme = max(anguloFisicoLeme - passoLeme, anguloRealLeme);
    }
    servoLeme.write(anguloFisicoLeme + offSetLeme);
  }
}
