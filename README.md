# ⛵ Veleiro RC
> Micro-veleiro RC de alta performance (38 cm) controlado via Android e HC-12 (433 MHz) com telemetria sincronizada, diagnóstico RF e avisos por voz

## 📖 Visão Geral
O projeto **Veleiro RC** é um micro-veleiro rádio controlado de alta performance projetado para operar no desafiador regime hidrodinâmico e aerodinâmico de baixo número de Reynolds ($Re < 50.000$).

O sistema conta com link de rádio bidirecional half-duplex sincronizado em 433 MHz através de módulos HC-12, permitindo controle proporcional com rate-limiter de 20 Hz, **automação embarcada Nível 2 + Biruta Magnética Sem Furo (`MPU6050` + `QMC5883L` + `AS5600`)**, alívio automático de rajadas (*Auto-Gust*), controle automático de vela pela curva polar (*Auto-Vela*), piloto de Rumo/Vento, cambada coordenada 1-toque (*Auto-Tack*), missões autônomas multi-perna com radar *Dead-Reckoning*, telemetria em tempo real, avisos por voz (TTS), *Navigator's Sweep* e proteção em camadas (*Failsafe* de 5 s e *Watchdog Timer* de 2 s com proteção `.init3`).

## 📊 Especificações Técnicas Resumidas

| Parâmetro | Especificação |
| :--- | :--- |
| **Comprimento de Fora a Fora (LOA)** | 38,0 cm (~36,5 cm LWL) |
| **Altura Total da Mastreação** | 55,0 cm (mastro a ~17,3 cm da proa) |
| **Deslocamento Calibrado em Água** | ~710 g (borda livre ~2,0 cm, $GM \approx 6,74\text{ cm}$) |
| **Bateria de Propulsão/Lógica** | LiPo 2S RC fixa (recarga JST-XH pela escotilha dianteira) |
| **Alimentação Eletrônica** | Dual Buck isolado (6,0 V servos / 5,0 V lógica e rádio) |
| **Transceptor de Rádio** | Módulos HC-12 433 MHz (Hardware Serial 9600 bps, polling sincronizado) |
| **Antena** | Coaxial RG174 até o topo do mastro (55 cm) com mola helicoidal 433 MHz |
| **Microcontrolador (MCU)** | Arduino Nano / Pro Mini (ATmega328P 16 MHz, Firmware v16.0) |
| **Sensores Nível 2 (I2C)** | `MPU6050` (IMU 6-DOF) + `QMC5883L` (Bússola 3D) + `AS5600` (Biruta sem furo) |
| **Atuadores** | Micro Servo Leme + MG996R Metal Gear (escota da vela via Lookup Table) |
| **Velas** | Tyvek® Hard Structure (Série 10) termo-restaurado |
| **Estrutura do Casco** | Madeira balsa reforçada com epóxi, quilha translúcida e bulbo de porcas M10 resinado |

## 📁 Estrutura do Repositório

```text
Veleiro/
├── ArduinoEmbarcado/Veleiro/
│   └── Veleiro.ino                        # Firmware embarcado v16.0 (Nível 2 + I2C + EEPROM + Proto v2.0)
├── ControleCelular/ControleVeleiro/       # Estação de controle Android v4.0 (Kotlin)
│   ├── app/src/main/
│   │   ├── java/.../MainActivity.kt        # Cockpit, Piloto Rumo/Vento, Missões & Calibração
│   │   ├── java/.../VeleiroProtocol.kt     # Protocolo binário v2.0 + Curva Polar + Presets
│   │   ├── java/.../NavalCockpitView.kt    # Rosa dos ventos, AWA/TWD, vela/leme & clinômetro
│   │   └── java/.../DeadReckoningRadarView.kt # Radar DR ao vivo para missões
│   └── build.gradle.kts
├── ControleCelular/ControleVeleiroV4.apk  # APK compilado v4.0
└── docs/                                  # Documentação de engenharia naval e eletrônica
    ├── AUDIT_REPORT.md                    # Relatório Completo de Auditoria Técnica
    ├── images/                            # Recortes fotogramétricos e de inspeção
    ├── FIRMWARE_REFERENCE.md              # Referência do firmware v15.0
    ├── ANDROID_APP.md                     # Arquitetura e recursos táticos do app v3.0
    ├── COMMUNICATION_PROTOCOL.md          # Protocolo binário sincronizado HC-12
    ├── ELECTRONICS.md                     # Projeto elétrico, Dual-Buck e bastão TX
    ├── NAVAL_CONSTRUCTION.md              # Construção, hidrostática real e vedação IP67/IP68
    ├── TROUBLESHOOTING.md                 # Histórico, pendências físicas e diagnóstico rápido
    └── GUIA_DE_MONTAGEM.md                # Guia unificado Parte 4 + Nível 2 + Biruta AS5600
```

## 📚 Documentação Técnica
- 🛠️ [Guia Completo de Montagem Passo a Passo (Parte 4 + Nível 2)](docs/GUIA_DE_MONTAGEM.md)
- 📋 [Relatório Completo de Auditoria Técnica](docs/AUDIT_REPORT.md)
- 📖 [Referência do Firmware (v16.0)](docs/FIRMWARE_REFERENCE.md)
- 📱 [Aplicativo Android (v4.0)](docs/ANDROID_APP.md)
- 🔌 [Protocolo de Comunicação](docs/COMMUNICATION_PROTOCOL.md)
- ⚡ [Eletrônica e Energia](docs/ELECTRONICS.md)
- ⛵ [Construção Naval e Vedação](docs/NAVAL_CONSTRUCTION.md)
- 🔧 [Guia de Troubleshooting](docs/TROUBLESHOOTING.md)

## 🚀 Como Executar

### 1. Gravação do Firmware (Arduino Nano / Pro Mini)
1. Abra `ArduinoEmbarcado/Veleiro/Veleiro.ino` na Arduino IDE.
2. Selecione `Arduino Nano` (ATmega328P ou Old Bootloader) e grave via cabo USB.
3. *(Opcional)* Meça a bateria com multímetro e ajuste `tensaoRefInterna` caso haja desvio do bandgap de 1,1 V.

### 2. Aplicativo Android (v4.0)
1. Instale o APK `ControleCelular/ControleVeleiroV4.apk` ou compile `ControleCelular/ControleVeleiro/` no Android Studio.
2. Conecte o bastão TX HC-12 ao smartphone via cabo USB OTG.
3. Conceda a permissão USB, ligue a chave estanque do barco e confira o status `LINK RF OK`.
