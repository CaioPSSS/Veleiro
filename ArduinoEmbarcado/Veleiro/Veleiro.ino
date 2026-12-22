// =========================================================================================
// CÓDIGO VELEIRO RC v16.1 - AUTOMAÇÃO NÍVEL 2 + BIRUTA AS5600 + PROTOCOLO v2.0
// =========================================================================================
// Hardware: Arduino Pro Mini / Nano (ATmega328P @ 16MHz, 5V)
// Rádio: HC-12 nos pinos D0 (RX) e D1 (TX) via Hardware Serial (9600 bps)
// Barramento I2C (A4=SDA, A5=SCL, timeout hardware 3ms ativo + pull-up seguro c/ ou s/ sensores):
//   - MPU6050 (0x68/0x69): Roll, Pitch, GyroZ, Auto-Gust & VPP Vento
//   - QMC5883L (0x0D) / HMC5883L (0x1E): Bússola 3D Tilt-Compensated + Harmônica Biruta
//   - AS5600 (0x36): Biruta Magnética sem furo (AWA -180..+180 + Diagnóstico de Ímã)
// LEDs COLREG: Vermelho (D2), Verde (D3), Branco (D4)
// Bateria: LiPo 2S no pino A0 (Divisor 100k/10k + cap 100nF)
// Servos: Leme (D9), Vela MG996R (D10)
// =========================================================================================

#include <Servo.h>
#include <Wire.h>
#include <EEPROM.h>
#include <math.h>
#include <avr/wdt.h>
#include <avr/io.h>
#include <avr/pgmspace.h>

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
// PINOS
// ===============================
const int pinoBateria   = A0;
const int pinoServoLeme = 9;
const int pinoServoVela = 10;

const int pinoLedR      = 2; // Bombordo (Vermelho)
const int pinoLedG      = 3; // Estibordo (Verde)
const int pinoLedW      = 4; // Alcançado (Branco)

// ===============================
// PROTOCOLO SERIAL v1.0 (LEGADO) & v2.0
// ===============================
const byte HDR_CMD_V1    = 0xC0; // 5B: [C0, Leme, Vela, Flags, Chk]
const byte HDR_TEL_V1    = 0xC1; // 4B: [C1, StatusHex, BatByte, Chk]
const byte HDR_CFG_V2    = 0xC2; // 8B: [C2, SubCmd, P0, P1, P2, P3, SeqId, Chk]
const byte HDR_TEL_V2    = 0xC3; // 15B
const byte HDR_CMD_V2    = 0xC4; // 7B: [C4, Leme, Vela, ModeFlags, TgtL, TgtH, Chk]

enum ModoOperacao : byte {
  MODO_MANUAL  = 0,
  MODO_RUMO    = 1,
  MODO_VENTO   = 2,
  MODO_MISSAO  = 3
};

// Flags RX v1
const byte V1_FLAG_LED_MASK    = 0x01;
const byte V1_FLAG_REQTEL_MASK = 0x02;

// Flags RX v2 (0xC4 ModeFlags)
const byte V2_MODE_MASK        = 0x03;
const byte V2_FLAG_AUTOVELA    = 0x04;
const byte V2_FLAG_AUTOGUST    = 0x08;
const byte V2_FLAG_LED_ON      = 0x10;
const byte V2_FLAG_REQTEL      = 0x20;
const byte V2_FLAG_FS_RTH      = 0x40;

byte rxBuf[8];
byte rxLen = 0;
byte rxExpected = 0;
unsigned long tempoUltimoByteSerial = 0;
const unsigned long timeoutSerial = 50;

bool usarProtocoloV2 = true; // Alterna para V1 se receber 0xC0, volta para V2 se receber 0xC4/0xC2
bool telemetriaAgendada = false;
bool respostaTelV2 = true;
unsigned long tempoEnvioTelemetria = 0;
const unsigned long atrasoTurnaroundMs = 6;

bool resetPorWatchdog = false;
bool failsafeOcorreu = false;
byte contadorCmdJanela = 0;
byte lastAckSeq = 0;

// ===============================
// EEPROM CONFIG (Persistência com Magic + CRC8)
// ===============================
const uint16_t EEPROM_MAGIC = 0x5636; // "V6"

struct ConfigEEPROM {
  uint16_t magic;
  float offRollDeg;
  float offPitchDeg;
  float gyroZBias;
  float magOffX, magOffY, magOffZ;
  float magScaleX, magScaleY, magScaleZ;
  float vaneHarmCosX, vaneHarmSinX;
  float vaneHarmCosY, vaneHarmSinY;
  float vaneHarmCosZ, vaneHarmSinZ;
  uint16_t zeroBirutaRaw;
  int16_t offsetMagDeg;
  uint8_t kpX10;          // Padrão 18 (1.8)
  uint8_t kdX10;          // Padrão 12 (1.2)
  uint8_t limiteGustDeg;  // Padrão 22°
  uint8_t axisInvertMask; // bit0=LemePiloto, bit1=Roll, bit2=GyroZ, bit3=Biruta, bit4=SwapXY_IMU
  uint16_t twdManualDeg;  // Padrão 0°
  uint8_t crc;
};

ConfigEEPROM cfg;

uint8_t calcCrc8(const uint8_t* data, size_t len) {
  uint8_t crc = 0x00;
  for (size_t i = 0; i < len; i++) {
    uint8_t b = data[i];
    for (uint8_t k = 0; k < 8; k++) {
      uint8_t mix = (crc ^ b) & 0x01;
      crc >>= 1;
      if (mix) crc ^= 0x8C;
      b >>= 1;
    }
  }
  return crc;
}

void carregarConfigPadrao() {
  cfg.magic = EEPROM_MAGIC;
  cfg.offRollDeg = 0.0f;
  cfg.offPitchDeg = 0.0f;
  cfg.gyroZBias = 0.0f;
  cfg.magOffX = 0.0f; cfg.magOffY = 0.0f; cfg.magOffZ = 0.0f;
  cfg.magScaleX = 1.0f; cfg.magScaleY = 1.0f; cfg.magScaleZ = 1.0f;
  cfg.vaneHarmCosX = 0.0f; cfg.vaneHarmSinX = 0.0f;
  cfg.vaneHarmCosY = 0.0f; cfg.vaneHarmSinY = 0.0f;
  cfg.vaneHarmCosZ = 0.0f; cfg.vaneHarmSinZ = 0.0f;
  cfg.zeroBirutaRaw = 0;
  cfg.offsetMagDeg = 0;
  cfg.kpX10 = 18;
  cfg.kdX10 = 12;
  cfg.limiteGustDeg = 22;
  cfg.axisInvertMask = 0;
  cfg.twdManualDeg = 0;
  cfg.crc = calcCrc8((const uint8_t*)&cfg, sizeof(ConfigEEPROM) - 1);
}

void salvarEEPROM() {
  cfg.magic = EEPROM_MAGIC;
  cfg.crc = calcCrc8((const uint8_t*)&cfg, sizeof(ConfigEEPROM) - 1);
  EEPROM.put(0, cfg);
}

void carregarEEPROM() {
  ConfigEEPROM tmp;
  EEPROM.get(0, tmp);
  if (tmp.magic == EEPROM_MAGIC && tmp.crc == calcCrc8((const uint8_t*)&tmp, sizeof(ConfigEEPROM) - 1)) {
    cfg = tmp;
  } else {
    carregarConfigPadrao();
  }
}

// ===============================
// BATERIA (CALIBRAÇÃO FINA + MÉDIA APARADA + EMA)
// ===============================
const float tensaoRefInterna  = 1.100f;
const float fatorDivisor      = 11.0f;
const float voltExcelente     = 7.6f;
const float voltAlerta        = 7.4f;
const float voltCritica       = 7.1f;
const float voltPerigo        = 7.0f;
const float alphaEMA          = 0.30f;

float leituras[5];
int indiceLeitura = 0;
float voltagemMedia = 7.4f;

unsigned long tempoAtual = 0;
unsigned long tempoAnteriorBateria = 0;
const unsigned long intervaloBateria = 500;
unsigned long ultimoPing = 0;
const unsigned long intervaloPingFallback = 5000;
unsigned long ultimoSweep = 0;
const unsigned long intervaloSweep = 5000;

// ===============================
// LEDS / NAVIGATOR'S SWEEP
// ===============================
bool LedOn = false;
int modoLed = 0; // 0: Normal, 1: Sweep, 2: Sweep Duplo, 3: Pulso, 4: Strobe
unsigned long tempoAnimacaoLed = 0;

// ===============================
// SERVOS & LOOKUP TABLE (em PROGMEM p/ poupar SRAM)
// ===============================
Servo servoLeme;
Servo servoVela;

const int limiteSupVela = 135;
const int limiteInfVela = 45;
const int limiteSupLeme = 125;
const int limiteInfLeme = 55;
const int offSetLeme = 10;

// Tabela cosseno 45..135 pré-computada em Flash (256 bytes)
const byte tabelaVela[256] PROGMEM = {
   45, 50, 52, 54, 55, 56, 58, 59, 60, 61, 62, 63, 64, 65, 65, 66,
   67, 68, 68, 69, 70, 71, 71, 72, 72, 73, 74, 74, 75, 75, 76, 77,
   77, 78, 78, 79, 79, 80, 80, 81, 81, 82, 82, 83, 83, 84, 84, 85,
   85, 86, 86, 87, 87, 88, 88, 88, 89, 89, 90, 90, 91, 91, 91, 92,
   92, 93, 93, 94, 94, 94, 95, 95, 96, 96, 96, 97, 97, 98, 98, 98,
   99, 99,100,100,100,101,101,101,102,102,103,103,103,104,104,104,
  105,105,105,106,106,107,107,107,108,108,108,109,109,109,110,110,
  110,111,111,111,112,112,112,113,113,113,114,114,114,115,115,115,
  116,116,116,117,117,117,118,118,118,119,119,119,120,120,120,121,
  121,121,122,122,122,123,123,123,124,124,124,125,125,125,126,126,
  126,127,127,127,128,128,128,129,129,129,130,130,130,131,131,131,
  132,132,132,133,133,133,134,134,134,135,135,135,135,135,135,135,
  135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,
  135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,
  135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,
  135,135,135,135,135,135,135,135,135,135,135,135,135,135,135,135
};

byte cmdManualLeme = 128;
byte cmdManualVela = 0;
byte alvoEfetivoLeme = 128;
byte alvoEfetivoVela = 0;

int anguloFisicoLeme = 90;
int byteFisicoVela = 0;
byte lemeAtualByte = 128;

const int intervaloPasso = 12;
unsigned long tempoUltimoPassoServo = 0;
const int passoLeme = 3;
const int passoVela = 1;

// ===============================
// SENSORES I2C & ESTADO NAVEGAÇÃO
// ===============================
bool mpuOnline = false;
byte mpuAddr = 0x68;
bool compOnline = false;
byte compAddr = 0x0D; // 0x0D = QMC5883L, 0x1E = HMC5883L
bool as5600Online = false;
byte as5600MagnetState = 0; // 0=Ausente, 1=Ideal, 2=Fraco(ML), 3=Forte(MH)

float rollDeg = 0.0f;
float pitchDeg = 0.0f;
float rollBruto = 0.0f;
float pitchBruto = 0.0f;
float gyroZDps = 0.0f;
float gyroZRawDps = 0.0f;

float headingDeg = 0.0f;       // 0..359.9
float headingGyroRel = 0.0f;   // Fallback se apenas MPU estiver conectado
float awaDeg = 0.0f;           // -180..+180
uint16_t as5600Raw = 0;
float windKnotsEst = 0.0f;

unsigned long tempoLastImu = 0;
unsigned long tempoLastMag = 0;
unsigned long tempoLastI2cProbe = 0;

// Calibração em tempo real (Bússola 360° ou Harmônica Biruta 360°)
byte calEstado = 0; // 0=Off, 1=Coleta Mag 360, 2=Coleta Harmônica Biruta
float calMinX, calMaxX, calMinY, calMaxY, calMinZ, calMaxZ;
float calSumCosX, calSumSinX, calSumCosY, calSumSinY, calSumCosZ, calSumSinZ;
uint16_t calHarmCount = 0;
float lastMagRawX = 0, lastMagRawY = 0, lastMagRawZ = 0;

// ===============================
// CONTROLE AUTÔNOMO NÍVEL 2
// ===============================
byte modoAtivo = MODO_MANUAL;
bool autoVelaAtivo = false;
bool autoGustAtivo = true;
bool failsafeRthAtivo = false;
bool gustAliviandoAgora = false;
float gustReductionByte = 0.0f;

int16_t targetAngleDeg = 0; // 0..359 (Rumo) ou -180..+180 (Vento)
float pidIntegral = 0.0f;
unsigned long tempoLastPid = 0;

// Auto-Tack (Cambada/Jaibe coordenado)
byte tackFase = 0; // 0=Inativo, 1=Acelerar/Aliviar, 2=Virar Leme, 3=Estabilizar
unsigned long tackTimer = 0;
int8_t tackDir = 1; // -1 Bombordo, +1 Estibordo
float tackTargetHeading = 0.0f;
float tackTargetAwa = 0.0f;
byte tackReturnMode = MODO_RUMO;

// Missão Nível 2 (até 6 pernas)
struct LegMissao {
  byte tipo;          // 0=Rumo, 1=Vento, 2=Pairar
  int16_t angulo;     // 0..359 ou -180..+180
  uint8_t duracaoSeg; // 1..250 s
};

LegMissao missaoPernas[6];
byte missaoTotalPernas = 0;
byte missaoPernaAtual = 0;
bool missaoLoop = false;
bool missaoPausada = false;
bool missaoConcluida = false;
unsigned long missaoInicioPernaMs = 0;

// Dead-Reckoning (estimativa simples de posição relativa ao ponto de partida)
float drPosX = 0.0f; // Leste (+) metros estimados
float drPosY = 0.0f; // Norte (+) metros estimados
unsigned long tempoLastDr = 0;
bool rthEmExecucao = false;

// Failsafe
unsigned long tempoUltimoComando = 0;
const unsigned long intervaloFailsafe = 5000;
bool failsafeAtivo = true;

// ===============================
// FUNÇÕES UTILITÁRIAS ANGULARES
// ===============================
float wrap180(float deg) {
  while (deg > 180.0f) deg -= 360.0f;
  while (deg <= -180.0f) deg += 360.0f;
  return deg;
}

float wrap360(float deg) {
  while (deg >= 360.0f) deg -= 360.0f;
  while (deg < 0.0f) deg += 360.0f;
  return deg;
}

// ===============================
// UTILITÁRIOS I2C SEGUROS (COM DETECÇÃO DE TIMEOUT E ABORTO RÁPIDO)
// ===============================
bool i2cBusTravado = false;

bool i2cPing(byte addr) {
  Wire.clearWireTimeoutFlag();
  Wire.beginTransmission(addr);
  byte err = Wire.endTransmission();
  if (err == 5 || Wire.getWireTimeoutFlag()) {
    Wire.clearWireTimeoutFlag();
    i2cBusTravado = true;
    return false;
  }
  return (err == 0);
}

bool i2cWriteReg(byte addr, byte reg, byte val) {
  Wire.clearWireTimeoutFlag();
  Wire.beginTransmission(addr);
  Wire.write(reg);
  Wire.write(val);
  byte err = Wire.endTransmission();
  if (err == 5 || Wire.getWireTimeoutFlag()) {
    Wire.clearWireTimeoutFlag();
    return false;
  }
  return (err == 0);
}

bool i2cReadBytes(byte addr, byte reg, byte count, byte* dest) {
  Wire.clearWireTimeoutFlag();
  Wire.beginTransmission(addr);
  Wire.write(reg);
  byte err = Wire.endTransmission(false);
  if (err != 0 || Wire.getWireTimeoutFlag()) {
    Wire.clearWireTimeoutFlag();
    return false;
  }
  byte got = Wire.requestFrom((uint8_t)addr, (uint8_t)count);
  if (Wire.getWireTimeoutFlag() || got < count) {
    Wire.clearWireTimeoutFlag();
    while (Wire.available()) Wire.read();
    return false;
  }
  for (byte i = 0; i < count; i++) {
    dest[i] = Wire.read();
  }
  return true;
}

void detectarEInicializarSensores() {
  i2cBusTravado = false;

  // 1. MPU6050 (0x68 ou 0x69)
  if (!mpuOnline) {
    byte cand = 0;
    if (i2cPing(0x68)) cand = 0x68;
    else if (!i2cBusTravado && i2cPing(0x69)) cand = 0x69;
    if (i2cBusTravado) return;
    if (cand != 0) {
      byte who = 0;
      if (i2cReadBytes(cand, 0x75, 1, &who) && (who == 0x68 || who == 0x70 || who == 0x71 || who == 0x72 || who == 0x98)) {
        mpuAddr = cand;
        i2cWriteReg(mpuAddr, 0x6B, 0x00); // Acorda
        i2cWriteReg(mpuAddr, 0x1A, 0x04); // DLPF ~20Hz
        i2cWriteReg(mpuAddr, 0x1B, 0x08); // Gyro ±500 dps
        i2cWriteReg(mpuAddr, 0x1C, 0x08); // Accel ±4g
        mpuOnline = true;
      }
    }
  }

  if (i2cBusTravado) return;

  // 2. Bússola QMC5883L (0x0D) ou HMC5883L (0x1E)
  if (!compOnline) {
    if (i2cPing(0x0D)) {
      compAddr = 0x0D;
      i2cWriteReg(compAddr, 0x0B, 0x01); // Set/Reset period
      i2cWriteReg(compAddr, 0x09, 0x1D); // Continuous, 200Hz, 8G, OSR 512
      compOnline = true;
    } else if (!i2cBusTravado && i2cPing(0x1E)) {
      compAddr = 0x1E;
      i2cWriteReg(compAddr, 0x00, 0x70); // 8-avg, 15Hz
      i2cWriteReg(compAddr, 0x01, 0x20); // Gain 1.3Ga
      i2cWriteReg(compAddr, 0x02, 0x00); // Continuous
      compOnline = true;
    }
  }

  if (i2cBusTravado) return;

  // 3. AS5600 (0x36)
  if (!as5600Online) {
    if (i2cPing(0x36)) {
      byte st = 0;
      if (i2cReadBytes(0x36, 0x0B, 1, &st)) {
        as5600Online = true;
      }
    }
  }
}

void lerMPU6050(float dt) {
  if (!mpuOnline) return;
  byte buf[14];
  if (!i2cReadBytes(mpuAddr, 0x3B, 14, buf)) {
    mpuOnline = false;
    return;
  }

  int16_t ax = (int16_t)((buf[0] << 8) | buf[1]);
  int16_t ay = (int16_t)((buf[2] << 8) | buf[3]);
  int16_t az = (int16_t)((buf[4] << 8) | buf[5]);
  int16_t gz = (int16_t)((buf[12] << 8) | buf[13]);

  // Suporte opcional a rotação 90° da plaquinha (bit4 de axisInvertMask)
  if (cfg.axisInvertMask & 0x10) {
    int16_t tmp = ax; ax = ay; ay = -tmp;
  }

  float fax = (float)ax;
  float fay = (float)ay;
  float faz = (float)az;

  // Roll (adernamento lateral) e Pitch (arfagem) em graus
  rollBruto  = atan2f(fay, sqrtf(fax * fax + faz * faz)) * 57.29578f;
  pitchBruto = atan2f(-fax, sqrtf(fay * fay + faz * faz)) * 57.29578f;

  float r = rollBruto - cfg.offRollDeg;
  float p = pitchBruto - cfg.offPitchDeg;
  if (cfg.axisInvertMask & 0x02) r = -r;

  // Filtro passa-baixa suave p/ compensar ondas curtas sem perder resposta a rajada
  rollDeg  = 0.25f * r + 0.75f * rollDeg;
  pitchDeg = 0.25f * p + 0.75f * pitchDeg;

  gyroZRawDps = (float)gz / 65.5f;
  float gzd = gyroZRawDps - cfg.gyroZBias;
  if (cfg.axisInvertMask & 0x04) gzd = -gzd;
  gyroZDps = gzd;

  // Integra rumo relativo do giroscópio (útil p/ fusão complementar e fallback)
  headingGyroRel = wrap360(headingGyroRel - gyroZDps * dt);
}

void lerAS5600() {
  if (!as5600Online) return;
  byte buf[4];
  if (!i2cReadBytes(0x36, 0x0B, 4, buf)) {
    as5600Online = false;
    as5600MagnetState = 0;
    return;
  }

  byte st = buf[0];
  bool md = (st & 0x20) != 0;
  bool ml = (st & 0x10) != 0;
  bool mh = (st & 0x08) != 0;
  if (!md) as5600MagnetState = 0;
  else if (ml) as5600MagnetState = 2; // Ímã fraco/longe
  else if (mh) as5600MagnetState = 3; // Ímã forte/perto demais
  else as5600MagnetState = 1;         // Ideal OK

  as5600Raw = ((uint16_t)(buf[1] & 0x0F) << 8) | buf[2];
  int16_t diff = (int16_t)as5600Raw - (int16_t)cfg.zeroBirutaRaw;
  float deg = (float)diff * (360.0f / 4096.0f);
  if (cfg.axisInvertMask & 0x08) deg = -deg;
  deg = wrap180(deg);

  // Filtro circular exponencial
  float err = wrap180(deg - awaDeg);
  awaDeg = wrap180(awaDeg + 0.30f * err);
}

void lerBussola() {
  if (!compOnline) return;
  int16_t rx = 0, ry = 0, rz = 0;
  byte buf[6];

  if (compAddr == 0x0D) {
    if (!i2cReadBytes(compAddr, 0x00, 6, buf)) { compOnline = false; return; }
    rx = (int16_t)((buf[1] << 8) | buf[0]);
    ry = (int16_t)((buf[3] << 8) | buf[2]);
    rz = (int16_t)((buf[5] << 8) | buf[4]);
  } else {
    if (!i2cReadBytes(compAddr, 0x03, 6, buf)) { compOnline = false; return; }
    rx = (int16_t)((buf[0] << 8) | buf[1]);
    rz = (int16_t)((buf[2] << 8) | buf[3]);
    ry = (int16_t)((buf[4] << 8) | buf[5]);
  }

  lastMagRawX = (float)rx;
  lastMagRawY = (float)ry;
  lastMagRawZ = (float)rz;

  // Coleta para calibração 360° Hard/Soft-Iron
  if (calEstado == 1) {
    if (lastMagRawX < calMinX) calMinX = lastMagRawX;
    if (lastMagRawX > calMaxX) calMaxX = lastMagRawX;
    if (lastMagRawY < calMinY) calMinY = lastMagRawY;
    if (lastMagRawY > calMaxY) calMaxY = lastMagRawY;
    if (lastMagRawZ < calMinZ) calMinZ = lastMagRawZ;
    if (lastMagRawZ > calMaxZ) calMaxZ = lastMagRawZ;
  }

  float mx = (lastMagRawX - cfg.magOffX) * cfg.magScaleX;
  float my = (lastMagRawY - cfg.magOffY) * cfg.magScaleY;
  float mz = (lastMagRawZ - cfg.magOffZ) * cfg.magScaleZ;

  // Coleta harmônica da interferência magnética do ímã da biruta (barco parado, girando a biruta 360°)
  if (calEstado == 2 && as5600Online) {
    float aRad = awaDeg * 0.0174533f;
    float cA = cosf(aRad);
    float sA = sinf(aRad);
    calSumCosX += mx * cA; calSumSinX += mx * sA;
    calSumCosY += my * cA; calSumSinY += my * sA;
    calSumCosZ += mz * cA; calSumSinZ += mz * sA;
    calHarmCount++;
  } else if (as5600Online) {
    float aRad = awaDeg * 0.0174533f;
    float cA = cosf(aRad);
    float sA = sinf(aRad);
    mx -= (cfg.vaneHarmCosX * cA + cfg.vaneHarmSinX * sA);
    my -= (cfg.vaneHarmCosY * cA + cfg.vaneHarmSinY * sA);
    mz -= (cfg.vaneHarmCosZ * cA + cfg.vaneHarmSinZ * sA);
  }

  // Compensação de inclinação 3D (Tilt Compensation) usando Roll/Pitch do MPU6050
  float rRad = rollDeg * 0.0174533f;
  float pRad = pitchDeg * 0.0174533f;
  float cosR = cosf(rRad), sinR = sinf(rRad);
  float cosP = cosf(pRad), sinP = sinf(pRad);

  float Xh = mx * cosP + my * sinR * sinP + mz * cosR * sinP;
  float Yh = my * cosR - mz * sinR;

  float magDeg = wrap360(atan2f(-Yh, Xh) * 57.29578f + (float)cfg.offsetMagDeg);

  // Fusão complementar circular: 15% Bússola + 85% Giroscópio integrado (elimina tremor)
  if (mpuOnline) {
    float err = wrap180(magDeg - headingGyroRel);
    headingGyroRel = wrap360(headingGyroRel + 0.15f * err);
    headingDeg = headingGyroRel;
  } else {
    float err = wrap180(magDeg - headingDeg);
    headingDeg = wrap360(headingDeg + 0.25f * err);
  }
}

// ===============================
// FÍSICA DO VELEIRO: AWA, FORÇA DO VENTO & AUTO-VELA
// ===============================
float obterAwaEfetivo() {
  if (as5600Online && as5600MagnetState != 0) {
    return awaDeg;
  }
  // Vento virtual via TWD marcado no App - Rumo do barco
  return wrap180((float)cfg.twdManualDeg - headingDeg);
}

byte calcularVelaPolar(float awaAbsDeg) {
  // Curva polar: 0..45°=240 (Orça), 90°=135 (Través), 135°=65 (Largo), 180°=15 (Popa)
  if (awaAbsDeg <= 45.0f) return 240;
  if (awaAbsDeg <= 90.0f) {
    float t = (awaAbsDeg - 45.0f) / 45.0f;
    return (byte)(240.0f - t * 105.0f);
  }
  if (awaAbsDeg <= 135.0f) {
    float t = (awaAbsDeg - 90.0f) / 45.0f;
    return (byte)(135.0f - t * 70.0f);
  }
  float t = (awaAbsDeg - 135.0f) / 45.0f;
  return (byte)(65.0f - t * 50.0f);
}

void atualizarEstimativaVentoVPP() {
  if (!mpuOnline) {
    windKnotsEst = 0.0f;
    return;
  }
  float absRoll = fabsf(rollDeg);
  // Escala calibrada do VPP do casco 38 cm (c/ twist): 4.9°=4kt, 10.7°=6kt, 18.5°=8kt, 27.2°=10kt, 36.6°=12kt
  float velaFactor = 0.45f + 0.55f * ((float)byteFisicoVela / 255.0f);
  float rollEq = absRoll / velaFactor;
  float kts = 0.0f;
  if (rollEq > 1.5f) {
    kts = 2.0f * sqrtf(rollEq);
  }
  if (kts > 25.0f) kts = 25.0f;
  windKnotsEst = 0.15f * kts + 0.85f * windKnotsEst;
}

// ===============================
// CONTROLE AUTÔNOMO, TACK & MISSÃO NÍVEL 2
// ===============================
byte calcularLemePID(float erroDeg, float dt) {
  float kp = (float)cfg.kpX10 / 10.0f;
  float kd = (float)cfg.kdX10 / 10.0f;
  const float ki = 0.18f;

  if (fabsf(erroDeg) < 35.0f) {
    pidIntegral = constrain(pidIntegral + erroDeg * ki * dt, -25.0f, 25.0f);
  } else {
    pidIntegral *= 0.90f;
  }

  float dTerm = mpuOnline ? (-kd * gyroZDps) : 0.0f;
  float out = (erroDeg * kp) + pidIntegral + dTerm;
  if (cfg.axisInvertMask & 0x01) out = -out;

  int cmd = 128 + (int)constrain(out, -115.0f, 115.0f);
  return (byte)constrain(cmd, 0, 255);
}

void iniciarAutoTack(byte dirCode, byte anguloPost) {
  if (!compOnline && !mpuOnline && !as5600Online) return;
  tackDir = 1;
  float awa = obterAwaEfetivo();
  if (dirCode == 1) tackDir = -1;
  else if (dirCode == 2) tackDir = 1;
  else tackDir = (awa >= 0.0f) ? -1 : 1; // Troca de amura cruzando o vento

  float passo = (anguloPost >= 30 && anguloPost <= 140) ? (float)anguloPost : 90.0f;
  tackTargetHeading = wrap360(headingDeg + (float)tackDir * passo);
  tackTargetAwa = -awa;
  if (fabsf(tackTargetAwa) < 42.0f) tackTargetAwa = (awa >= 0.0f) ? -48.0f : 48.0f;
  tackReturnMode = (modoAtivo == MODO_VENTO) ? MODO_VENTO : MODO_RUMO;
  tackFase = 1;
  tackTimer = tempoAtual;
  pidIntegral = 0.0f;
}

void carregarMissaoPadrao() {
  missaoTotalPernas = 2;
  missaoPernas[0] = { 1, 90, 25 };
  missaoPernas[1] = { 1, -90, 25 };
}

void executarControleAutonomo(float dt) {
  float awaAtual = obterAwaEfetivo();

  // 1. Dead-Reckoning simples (~0.6 m/s quando há vento ou vela ativa)
  if (tempoLastDr == 0) tempoLastDr = tempoAtual;
  if (tempoAtual - tempoLastDr >= 250) {
    float dtDr = (tempoAtual - tempoLastDr) / 1000.0f;
    tempoLastDr = tempoAtual;
    if (compOnline || mpuOnline) {
      float speed = (windKnotsEst > 2.5f) ? constrain(0.18f + 0.055f * windKnotsEst, 0.25f, 0.76f) : 0.35f;
      if (modoAtivo == MODO_MISSAO && missaoTotalPernas > 0 && missaoPernas[missaoPernaAtual].tipo == 2) {
        speed = 0.0f;
      }
      float hRad = headingDeg * 0.0174533f;
      drPosY += speed * cosf(hRad) * dtDr; // Norte
      drPosX += speed * sinf(hRad) * dtDr; // Leste
    }
  }

  // 2. Definição base do Leme e Vela conforme modo / failsafe / cambada
  if (failsafeAtivo) {
    if (failsafeRthAtivo && (compOnline || mpuOnline) && (drPosX * drPosX + drPosY * drPosY > 9.0f)) {
      rthEmExecucao = true;
      float rumoCasa = wrap360(atan2f(-drPosX, -drPosY) * 57.29578f);
      // Proteção de zona morta contra o vento (±45°)
      float diffVento = wrap180(rumoCasa - (float)cfg.twdManualDeg);
      if (fabsf(diffVento) < 45.0f) {
        rumoCasa = wrap360((float)cfg.twdManualDeg + ((diffVento >= 0.0f) ? 48.0f : -48.0f));
      }
      float erro = wrap180(rumoCasa - headingDeg);
      alvoEfetivoLeme = calcularLemePID(erro, dt);
      alvoEfetivoVela = calcularVelaPolar(fabsf(awaAtual));
    } else {
      rthEmExecucao = false;
      alvoEfetivoLeme = 128;
      alvoEfetivoVela = 0;
    }
  } else if (tackFase > 0) {
    rthEmExecucao = false;
    unsigned long el = tempoAtual - tackTimer;
    if (tackFase == 1) {
      // Estágio 1 (400ms): alivia leve a vela e mantém proa firme p/ embalo
      alvoEfetivoVela = (byte)max(0, (int)cmdManualVela - 35);
      alvoEfetivoLeme = 128;
      if (el >= 400) { tackFase = 2; tackTimer = tempoAtual; }
    } else if (tackFase == 2) {
      // Estágio 2 (até 2600ms): leme a 70% de curso sem estolar
      alvoEfetivoVela = autoVelaAtivo ? calcularVelaPolar(fabsf(awaAtual)) : cmdManualVela;
      int defl = 85 * tackDir;
      if (cfg.axisInvertMask & 0x01) defl = -defl;
      alvoEfetivoLeme = (byte)constrain(128 + defl, 25, 230);
      float erro = (tackReturnMode == MODO_VENTO)
                     ? wrap180(tackTargetAwa - awaAtual)
                     : wrap180(tackTargetHeading - headingDeg);
      if (fabsf(erro) < 16.0f || el >= 2600) {
        tackFase = 3;
        tackTimer = tempoAtual;
      }
    } else {
      // Estágio 3 (800ms): estabiliza no novo rumo/amura
      modoAtivo = tackReturnMode;
      targetAngleDeg = (int16_t)((tackReturnMode == MODO_VENTO) ? tackTargetAwa : tackTargetHeading);
      float erro = (tackReturnMode == MODO_VENTO)
                     ? wrap180((float)targetAngleDeg - awaAtual)
                     : wrap180((float)targetAngleDeg - headingDeg);
      alvoEfetivoLeme = calcularLemePID(erro, dt);
      alvoEfetivoVela = autoVelaAtivo ? calcularVelaPolar(fabsf(awaAtual)) : cmdManualVela;
      if (el >= 800) tackFase = 0;
    }
  } else if (modoAtivo == MODO_MISSAO && missaoTotalPernas > 0 && !missaoPausada) {
    rthEmExecucao = false;
    LegMissao& leg = missaoPernas[missaoPernaAtual];
    if (tempoAtual - missaoInicioPernaMs >= (unsigned long)leg.duracaoSeg * 1000UL) {
      if (missaoPernaAtual + 1 < missaoTotalPernas) {
        missaoPernaAtual++;
        missaoInicioPernaMs = tempoAtual;
        pidIntegral = 0.0f;
      } else if (missaoLoop) {
        missaoPernaAtual = 0;
        missaoInicioPernaMs = tempoAtual;
        pidIntegral = 0.0f;
      } else {
        // Fim da missão: pairar com segurança
        modoAtivo = MODO_MANUAL;
        missaoConcluida = true;
        cmdManualLeme = 128;
        cmdManualVela = 0;
      }
    }

    if (modoAtivo == MODO_MISSAO) {
      LegMissao& cur = missaoPernas[missaoPernaAtual];
      if (cur.tipo == 2) {
        // Pairar seguro
        alvoEfetivoLeme = 128;
        alvoEfetivoVela = 0;
      } else if (cur.tipo == 1) {
        // Perna por Ângulo de Vento
        float erro = wrap180((float)cur.angulo - awaAtual);
        alvoEfetivoLeme = calcularLemePID(erro, dt);
        alvoEfetivoVela = calcularVelaPolar(fabsf((float)cur.angulo));
      } else {
        // Perna por Rumo Magnético
        float erro = wrap180((float)cur.angulo - headingDeg);
        alvoEfetivoLeme = calcularLemePID(erro, dt);
        alvoEfetivoVela = calcularVelaPolar(fabsf(awaAtual));
      }
    } else {
      alvoEfetivoLeme = cmdManualLeme;
      alvoEfetivoVela = cmdManualVela;
    }
  } else if (modoAtivo == MODO_RUMO && (compOnline || mpuOnline)) {
    rthEmExecucao = false;
    float erro = wrap180((float)targetAngleDeg - headingDeg);
    alvoEfetivoLeme = calcularLemePID(erro, dt);
    alvoEfetivoVela = autoVelaAtivo ? calcularVelaPolar(fabsf(awaAtual)) : cmdManualVela;
  } else if (modoAtivo == MODO_VENTO && (as5600Online || compOnline || mpuOnline)) {
    rthEmExecucao = false;
    float erro = wrap180((float)targetAngleDeg - awaAtual);
    alvoEfetivoLeme = calcularLemePID(erro, dt);
    alvoEfetivoVela = autoVelaAtivo ? calcularVelaPolar(fabsf((float)targetAngleDeg)) : cmdManualVela;
  } else {
    rthEmExecucao = false;
    alvoEfetivoLeme = cmdManualLeme;
    alvoEfetivoVela = autoVelaAtivo ? calcularVelaPolar(fabsf(awaAtual)) : cmdManualVela;
  }

  // 3. Camada Contínua de Proteção Anti-Rajada (Auto-Gust)
  if (autoGustAtivo && mpuOnline && !failsafeAtivo) {
    float absRoll = fabsf(rollDeg);
    float limiar = (float)cfg.limiteGustDeg;
    if (absRoll > limiar) {
      gustAliviandoAgora = true;
      float excesso = absRoll - limiar;
      float alvoReducao = constrain(excesso * 14.0f, 20.0f, 190.0f);
      if (alvoReducao > gustReductionByte) gustReductionByte = alvoReducao;
    } else {
      // Recuperação gradual para evitar "efeito chicote" na retranca
      gustReductionByte = max(0.0f, gustReductionByte - 65.0f * dt);
      gustAliviandoAgora = (gustReductionByte > 6.0f);
    }
    int vOut = (int)alvoEfetivoVela - (int)gustReductionByte;
    alvoEfetivoVela = (byte)constrain(vOut, 0, 255);
  } else {
    gustAliviandoAgora = false;
    gustReductionByte = 0.0f;
  }
}

// ===============================
// PROCESSAMENTO DE PACOTES (0xC0, 0xC2, 0xC4)
// ===============================
void processarSubComandoV2(byte sub, byte p0, byte p1, byte p2, byte p3, byte seqId) {
  lastAckSeq = seqId & 0x0F;
  switch (sub) {
    case 0x01: // Vento Manual, Limite Rajada e Máscara de Eixos
      cfg.twdManualDeg = (uint16_t)p0 | ((uint16_t)p1 << 8);
      if (cfg.twdManualDeg >= 360) cfg.twdManualDeg %= 360;
      cfg.limiteGustDeg = constrain(p2, 12, 35);
      cfg.axisInvertMask = p3;
      salvarEEPROM();
      break;

    case 0x02: // Cambada/Jaibe Coordenado
      iniciarAutoTack(p0, p1);
      break;

    case 0x03: // Calibração instantânea (IMU / Zero Biruta / Reset)
      if (p0 == 1 || p0 == 3) {
        cfg.offRollDeg = rollBruto;
        cfg.offPitchDeg = pitchBruto;
        cfg.gyroZBias = gyroZRawDps;
      }
      if (p0 == 2 || p0 == 3) {
        cfg.zeroBirutaRaw = as5600Raw;
      }
      if (p0 == 4) {
        carregarConfigPadrao();
      }
      salvarEEPROM();
      break;

    case 0x04: // Calibração Magnética 360° e Harmônica da Biruta
      if (p0 == 1) {
        calEstado = 1;
        calMinX = 32767.0f; calMaxX = -32768.0f;
        calMinY = 32767.0f; calMaxY = -32768.0f;
        calMinZ = 32767.0f; calMaxZ = -32768.0f;
      } else if (p0 == 2 && calEstado == 1) {
        calEstado = 0;
        float spanX = max(20.0f, calMaxX - calMinX);
        float spanY = max(20.0f, calMaxY - calMinY);
        float spanZ = max(20.0f, calMaxZ - calMinZ);
        float avgSpan = (spanX + spanY + spanZ) / 3.0f;
        cfg.magOffX = (calMaxX + calMinX) * 0.5f;
        cfg.magOffY = (calMaxY + calMinY) * 0.5f;
        cfg.magOffZ = (calMaxZ + calMinZ) * 0.5f;
        cfg.magScaleX = avgSpan / spanX;
        cfg.magScaleY = avgSpan / spanY;
        cfg.magScaleZ = avgSpan / spanZ;
        salvarEEPROM();
      } else if (p0 == 3) {
        calEstado = 2;
        calSumCosX = calSumSinX = 0.0f;
        calSumCosY = calSumSinY = 0.0f;
        calSumCosZ = calSumSinZ = 0.0f;
        calHarmCount = 0;
      } else if (p0 == 4 && calEstado == 2) {
        calEstado = 0;
        if (calHarmCount > 15) {
          float f = 2.0f / (float)calHarmCount;
          cfg.vaneHarmCosX = calSumCosX * f; cfg.vaneHarmSinX = calSumSinX * f;
          cfg.vaneHarmCosY = calSumCosY * f; cfg.vaneHarmSinY = calSumSinY * f;
          cfg.vaneHarmCosZ = calSumCosZ * f; cfg.vaneHarmSinZ = calSumSinZ * f;
          salvarEEPROM();
        }
      } else {
        calEstado = 0;
      }
      break;

    case 0x05: // Sintonia PID & Offset Norte Magnético
      cfg.kpX10 = constrain(p0, 5, 80);
      cfg.kdX10 = constrain(p1, 0, 60);
      cfg.offsetMagDeg = (int16_t)((uint16_t)p2 | ((uint16_t)p3 << 8));
      salvarEEPROM();
      break;

    case 0x06: // Upload de Perna de Missão
      {
        byte idx = p0 & 0x0F;
        byte tot = (p0 >> 4) & 0x0F;
        if (idx < 6 && tot >= 1 && tot <= 6) {
          missaoTotalPernas = tot;
          missaoPernas[idx].tipo = p1;
          if (p1 == 1) {
            missaoPernas[idx].angulo = ((int16_t)p2 * 2) - 180;
          } else {
            missaoPernas[idx].angulo = (int16_t)p2 * 2;
          }
          missaoPernas[idx].duracaoSeg = max((byte)1, p3);
        }
      }
      break;

    case 0x07: // Controle de Missão & Dead-Reckoning
      missaoLoop = (p1 != 0);
      if (p0 == 0) {
        modoAtivo = MODO_MANUAL;
        missaoPausada = false;
        missaoConcluida = false;
      } else if (p0 == 1) {
        if (missaoTotalPernas == 0) carregarMissaoPadrao();
        missaoPernaAtual = 0;
        missaoPausada = false;
        missaoConcluida = false;
        missaoInicioPernaMs = tempoAtual;
        pidIntegral = 0.0f;
        modoAtivo = MODO_MISSAO;
      } else if (p0 == 2) {
        missaoPausada = !missaoPausada;
      } else if (p0 == 3) {
        drPosX = 0.0f;
        drPosY = 0.0f;
      }
      break;
  }
}

void receberComandos() {
  if (rxLen > 0 && (tempoAtual - tempoUltimoByteSerial > timeoutSerial)) {
    rxLen = 0;
    rxExpected = 0;
  }

  while (Serial.available()) {
    byte dado = Serial.read();
    tempoUltimoByteSerial = millis();

    if (rxLen == 0) {
      if (dado == HDR_CMD_V1)      { rxBuf[0] = dado; rxLen = 1; rxExpected = 5; }
      else if (dado == HDR_CFG_V2) { rxBuf[0] = dado; rxLen = 1; rxExpected = 8; }
      else if (dado == HDR_CMD_V2) { rxBuf[0] = dado; rxLen = 1; rxExpected = 7; }
      continue;
    }

    rxBuf[rxLen++] = dado;
    if (rxLen < rxExpected) continue;

    // Validação de Checksum
    byte chk = 0;
    for (byte i = 0; i < rxExpected - 1; i++) chk += rxBuf[i];

    if (chk == rxBuf[rxExpected - 1]) {
      if (rxBuf[0] == HDR_CMD_V1) {
        usarProtocoloV2 = false;
        cmdManualLeme = rxBuf[1];
        cmdManualVela = rxBuf[2];
        byte fl = rxBuf[3];
        LedOn = (fl & V1_FLAG_LED_MASK) != 0;
        modoAtivo = MODO_MANUAL;
        autoVelaAtivo = false;
        if (fl & V1_FLAG_REQTEL_MASK) {
          telemetriaAgendada = true;
          respostaTelV2 = false;
          tempoEnvioTelemetria = tempoAtual + atrasoTurnaroundMs;
        }
      } else if (rxBuf[0] == HDR_CMD_V2) {
        usarProtocoloV2 = true;
        cmdManualLeme = rxBuf[1];
        cmdManualVela = rxBuf[2];
        byte mf = rxBuf[3];
        byte novoModo = mf & V2_MODE_MASK;
        if (novoModo != MODO_MISSAO) {
          missaoConcluida = false;
        }
        if (novoModo != modoAtivo) {
          if (novoModo == MODO_MISSAO) {
            if (!missaoConcluida) {
              if (missaoTotalPernas == 0) carregarMissaoPadrao();
              missaoPernaAtual = 0;
              missaoInicioPernaMs = tempoAtual;
              pidIntegral = 0.0f;
              modoAtivo = MODO_MISSAO;
            }
          } else {
            pidIntegral = 0.0f;
            modoAtivo = novoModo;
          }
        }
        autoVelaAtivo = (mf & V2_FLAG_AUTOVELA) != 0;
        autoGustAtivo = (mf & V2_FLAG_AUTOGUST) != 0;
        LedOn = (mf & V2_FLAG_LED_ON) != 0;
        failsafeRthAtivo = (mf & V2_FLAG_FS_RTH) != 0;
        targetAngleDeg = (int16_t)((uint16_t)rxBuf[4] | ((uint16_t)rxBuf[5] << 8));
        if (mf & V2_FLAG_REQTEL) {
          telemetriaAgendada = true;
          respostaTelV2 = true;
          tempoEnvioTelemetria = tempoAtual + atrasoTurnaroundMs;
        }
      } else if (rxBuf[0] == HDR_CFG_V2) {
        usarProtocoloV2 = true;
        processarSubComandoV2(rxBuf[1], rxBuf[2], rxBuf[3], rxBuf[4], rxBuf[5], rxBuf[6]);
        telemetriaAgendada = true;
        respostaTelV2 = true;
        tempoEnvioTelemetria = tempoAtual + atrasoTurnaroundMs;
      }

      if (contadorCmdJanela < 255) contadorCmdJanela++;
      tempoUltimoComando = tempoAtual;
      failsafeAtivo = false;
      rxLen = 0;
      rxExpected = 0;
    } else {
      // Re-sync em caso de ruído RF
      byte last = rxBuf[rxExpected - 1];
      rxLen = 0;
      rxExpected = 0;
      if (last == HDR_CMD_V1)      { rxBuf[0] = last; rxLen = 1; rxExpected = 5; }
      else if (last == HDR_CFG_V2) { rxBuf[0] = last; rxLen = 1; rxExpected = 8; }
      else if (last == HDR_CMD_V2) { rxBuf[0] = last; rxLen = 1; rxExpected = 7; }
    }
  }
}

// ===============================
// TELEMETRIA v1 (4B) & v2 (15B)
// ===============================
byte montarStatusSys() {
  byte flags = 0x00;
  if (voltagemMedia < voltCritica) flags |= 0x01;
  if (voltagemMedia < voltPerigo)  flags |= 0x02;
  if (resetPorWatchdog)            flags |= 0x04;
  if (failsafeOcorreu)             flags |= 0x08;
  byte up = (contadorCmdJanela > 15) ? 15 : contadorCmdJanela;
  contadorCmdJanela = 0;
  return (byte)((up << 4) | (flags & 0x0F));
}

byte montarBatByte() {
  float batNorm = (voltagemMedia - 6.5f) / (8.4f - 6.5f);
  return (byte)(constrain(batNorm, 0.0f, 1.0f) * 255.0f + 0.5f);
}

void enviarStatusV1() {
  byte st = montarStatusSys();
  byte bt = montarBatByte();
  byte chk = (byte)(HDR_TEL_V1 + st + bt);
  Serial.write(HDR_TEL_V1);
  Serial.write(st);
  Serial.write(bt);
  Serial.write(chk);
}

void enviarStatusV2() {
  byte pkt[15];
  pkt[0] = HDR_TEL_V2;
  pkt[1] = montarStatusSys();

  byte sFlags = 0x00;
  if (mpuOnline) sFlags |= 0x01;
  if (compOnline) sFlags |= 0x02;
  if (as5600Online) sFlags |= 0x04;
  sFlags |= ((as5600MagnetState & 0x03) << 3);
  if (gustAliviandoAgora) sFlags |= 0x20;
  sFlags |= ((modoAtivo & 0x03) << 6);
  pkt[2] = sFlags;

  pkt[3] = montarBatByte();

  uint16_t hd10 = (uint16_t)constrain((int)lroundf(headingDeg * 10.0f), 0, 3599);
  pkt[4] = (byte)(hd10 & 0xFF);
  pkt[5] = (byte)((hd10 >> 8) & 0xFF);

  pkt[6] = (byte)((int8_t)constrain((int)lroundf(rollDeg * 2.0f), -127, 127));
  pkt[7] = (byte)((int8_t)constrain((int)lroundf(pitchDeg * 2.0f), -127, 127));

  int16_t awaInt = (int16_t)constrain((int)lroundf(obterAwaEfetivo()), -180, 180);
  pkt[8] = (byte)(awaInt & 0xFF);
  pkt[9] = (byte)((awaInt >> 8) & 0xFF);

  pkt[10] = (byte)constrain((int)lroundf(windKnotsEst * 2.0f), 0, 60);
  pkt[11] = lemeAtualByte;
  pkt[12] = (byte)byteFisicoVela;

  byte legNib = 0;
  if (calEstado != 0) legNib = 0x0F;
  else if (rthEmExecucao) legNib = 0x0E;
  else if (modoAtivo == MODO_MISSAO && missaoTotalPernas > 0) legNib = (missaoPernaAtual + 1) & 0x0F;
  pkt[13] = (byte)(((lastAckSeq & 0x0F) << 4) | legNib);

  byte chk = 0;
  for (byte i = 0; i < 14; i++) chk += pkt[i];
  pkt[14] = chk;

  Serial.write(pkt, 15);
}

// ===============================
// BATERIA & NAVIGATOR'S SWEEP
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
  float mediaAparada = (leituras[1] + leituras[2] + leituras[3]) / 3.0f;
  voltagemMedia = (alphaEMA * mediaAparada) + ((1.0f - alphaEMA) * voltagemMedia);
  indiceLeitura = 0;
  if (voltagemMedia < voltPerigo) modoLed = 4;
}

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
    case 1:
      if (delta < 150)      { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW);  digitalWrite(pinoLedG, LOW); }
      else if (delta < 300) { digitalWrite(pinoLedR, LOW);  digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 450) { digitalWrite(pinoLedR, LOW);  digitalWrite(pinoLedW, LOW);  digitalWrite(pinoLedG, HIGH); }
      else modoLed = 0;
      break;
    case 2:
      if (delta < 100)      { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW);  digitalWrite(pinoLedG, LOW); }
      else if (delta < 200) { digitalWrite(pinoLedR, LOW);  digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 300) { digitalWrite(pinoLedR, LOW);  digitalWrite(pinoLedW, LOW);  digitalWrite(pinoLedG, HIGH); }
      else if (delta < 400) { digitalWrite(pinoLedR, LOW);  digitalWrite(pinoLedW, HIGH); digitalWrite(pinoLedG, LOW); }
      else if (delta < 500) { digitalWrite(pinoLedR, HIGH); digitalWrite(pinoLedW, LOW);  digitalWrite(pinoLedG, LOW); }
      else modoLed = 0;
      break;
    case 3:
      if (delta < 1200) {
        int p = (delta / 200) % 2;
        digitalWrite(pinoLedR, p); digitalWrite(pinoLedG, p); digitalWrite(pinoLedW, p);
      } else modoLed = 0;
      break;
  }
}

// ===============================
// ATUALIZAÇÃO SUAVE DOS SERVOS
// ===============================
void atualizarServos() {
  if (tempoAtual - tempoUltimoPassoServo < intervaloPasso) return;
  tempoUltimoPassoServo = tempoAtual;

  byte stepV = gustAliviandoAgora ? 4 : passoVela;
  if (byteFisicoVela < alvoEfetivoVela) {
    byteFisicoVela = min(byteFisicoVela + stepV, (int)alvoEfetivoVela);
  } else if (byteFisicoVela > alvoEfetivoVela) {
    byteFisicoVela = max(byteFisicoVela - stepV, (int)alvoEfetivoVela);
  }
  servoVela.write(pgm_read_byte(&tabelaVela[byteFisicoVela]));

  int anguloRealLeme = limiteInfLeme + (((long)alvoEfetivoLeme * (limiteSupLeme - limiteInfLeme)) + 127) / 255;
  if (anguloFisicoLeme < anguloRealLeme) {
    anguloFisicoLeme = min(anguloFisicoLeme + passoLeme, anguloRealLeme);
  } else if (anguloFisicoLeme > anguloRealLeme) {
    anguloFisicoLeme = max(anguloFisicoLeme - passoLeme, anguloRealLeme);
  }
  servoLeme.write(anguloFisicoLeme + offSetLeme);
  lemeAtualByte = (byte)constrain(((long)(anguloFisicoLeme - limiteInfLeme) * 255L + 35L) / (limiteSupLeme - limiteInfLeme), 0L, 255L);
}

// ===============================
// SETUP & LOOP PRINCIPAL
// ===============================
void setup() {
  resetPorWatchdog = ((mcusr_mirror & _BV(WDRF)) != 0);
  delay(50);

  Serial.begin(9600);
  while (Serial.available()) Serial.read();

  analogReference(INTERNAL);
  analogRead(pinoBateria);
  delay(15);
  int leituraInicial = analogRead(pinoBateria);
  voltagemMedia = (leituraInicial * tensaoRefInterna / 1023.0f) * fatorDivisor;
  for (int i = 0; i < 5; i++) leituras[i] = voltagemMedia;

  pinMode(pinoLedR, OUTPUT);
  pinMode(pinoLedG, OUTPUT);
  pinMode(pinoLedW, OUTPUT);
  digitalWrite(pinoLedR, LOW);
  digitalWrite(pinoLedG, LOW);
  digitalWrite(pinoLedW, LOW);

  carregarEEPROM();
  carregarMissaoPadrao();

  // Pré-carrega posições seguras antes do attach()
  servoLeme.write(anguloFisicoLeme + offSetLeme);
  servoVela.write(pgm_read_byte(&tabelaVela[byteFisicoVela]));
  servoLeme.attach(pinoServoLeme);
  servoVela.attach(pinoServoVela);

  // Arma o Watchdog ANTES de inicializar o barramento I2C
  wdt_enable(WDTO_2S);
  wdt_reset();

  // I2C com pull-up interno mantido (evita barramento em 0V quando sem sensores conectados na Etapa 1;
  // com GY-521/GY-271 conectados, os pull-ups de 4.7k p/ 3.3V grampeiam a linha em ~3.4V seguros)
  // e timeout incondicional de 3000 us (Wire.h do AVR 1.8.x não define macro WIRE_HAS_TIMEOUT!).
  Wire.begin();
  Wire.setClock(100000UL);
  Wire.setWireTimeout(3000, true);
  detectarEInicializarSensores();
  wdt_reset();

  tempoAtual = millis();
  tempoUltimoComando = tempoAtual;
  ultimoPing = tempoAtual;
  ultimoSweep = tempoAtual;
  tempoAnteriorBateria = tempoAtual;
  tempoLastImu = tempoAtual;
  tempoLastMag = tempoAtual;
  tempoLastPid = tempoAtual;
  tempoLastI2cProbe = tempoAtual;

  // Dispara sweep visual imediato no boot + pacote inicial de telemetria
  iniciarAnimacaoBateria();
  enviarStatusV2();
}

void loop() {
  wdt_reset();
  tempoAtual = millis();

  // 1. Bateria (500ms)
  if (tempoAtual - tempoAnteriorBateria >= intervaloBateria) {
    tempoAnteriorBateria = tempoAtual;
    int raw = analogRead(pinoBateria);
    leituras[indiceLeitura++] = (raw * tensaoRefInterna / 1023.0f) * fatorDivisor;
    if (indiceLeitura >= 5) processarBateria();
  }

  // 2. Reconexão a quente de sensores I2C ausentes (a cada 3s)
  if ((!mpuOnline || !compOnline || !as5600Online) && (tempoAtual - tempoLastI2cProbe >= 3000)) {
    tempoLastI2cProbe = tempoAtual;
    detectarEInicializarSensores();
  }

  // 3. IMU MPU6050 (50 Hz) + Bússola & Biruta AS5600 (20 Hz)
  if (tempoAtual - tempoLastImu >= 20) {
    float dt = (tempoAtual - tempoLastImu) / 1000.0f;
    tempoLastImu = tempoAtual;
    lerMPU6050(dt);
  }
  if (tempoAtual - tempoLastMag >= 50) {
    tempoLastMag = tempoAtual;
    lerAS5600();
    lerBussola();
    atualizarEstimativaVentoVPP();
  }

  // 4. Recepção HC-12 (Protocolo v1 + v2)
  receberComandos();

  // 5. Telemetria Sincronizada + Fallback Autônomo
  if (telemetriaAgendada && (long)(tempoAtual - tempoEnvioTelemetria) >= 0) {
    telemetriaAgendada = false;
    if (respostaTelV2) enviarStatusV2(); else enviarStatusV1();
    ultimoPing = tempoAtual;
  } else if (!telemetriaAgendada &&
             (tempoAtual - ultimoPing >= intervaloPingFallback) &&
             (tempoAtual - tempoUltimoByteSerial > 25)) {
    if (usarProtocoloV2) enviarStatusV2(); else enviarStatusV1();
    ultimoPing = tempoAtual;
  }

  // 6. Navigator's Sweep (5s)
  if (tempoAtual - ultimoSweep >= intervaloSweep) {
    iniciarAnimacaoBateria();
    ultimoSweep = tempoAtual;
  }

  // 7. Failsafe (5s sem RF)
  if ((tempoAtual - tempoUltimoComando) >= intervaloFailsafe) {
    if (!failsafeAtivo) {
      LedOn = true;
      failsafeAtivo = true;
      failsafeOcorreu = true;
      tackFase = 0;
    }
  }

  // 8. Piloto Automático / Missão / Auto-Vela / Anti-Rajada (25 Hz)
  if (tempoAtual - tempoLastPid >= 40) {
    float dtPid = (tempoAtual - tempoLastPid) / 1000.0f;
    tempoLastPid = tempoAtual;
    executarControleAutonomo(dtPid);
  }

  atualizarServos();
  atualizarLeds();
}
