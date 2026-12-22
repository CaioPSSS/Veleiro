# Referência do Firmware - Veleiro RC (v16.1)

## 1. Visão Geral do Firmware
Este documento descreve o funcionamento do firmware **Veleiro.ino v16.1** para o micro-veleiro RC de 38 cm:
- **Plataforma:** Arduino Pro Mini / Nano (ATmega328P 16MHz)
- **Comunicação:** HC-12 em 433 MHz via Hardware Serial (`D0`/`D1`) com protocolo half-duplex sincronizado v2.0 (`0xC4`/`0xC2`/`0xC3`) e retrocompatibilidade v1.0 (`0xC0`/`0xC1`)
- **Barramento I2C Plug-and-Play (`A4`/`A5`):** Detecção automática no boot + reconexão a quente a cada 3 s para `MPU6050` (`0x68`/`0x69`), `QMC5883L` (`0x0D`) / `HMC5883L` (`0x1E`) e `AS5600` (`0x36`), mantendo pull-up fraco interno ativo (evita barramento flutuando em `0 V` quando sem sensores conectados, ficando grampeado em `~3,4 V` pelos resistores `4,7 kΩ` de `3,3 V` dos módulos quando instalados) e timeout de hardware incondicional `Wire.setWireTimeout(3000, true)`
- **Segurança Ativa:** Proteção contra bootloop de Watchdog na seção `.init3`, Watchdog Timer de 2 s, timeout serial (50 ms), pré-posicionamento de servos antes do `attach()`, `tabelaVela` em `PROGMEM` (poupando 256 bytes de SRAM) e failsafe de 5 s (Pairar Seguro ou Retorno DR opcional)
- **Persistência EEPROM:** Estrutura `ConfigEEPROM` protegida por Magic `0x5636` e CRC8

## 2. Dependências Nativas (Zero Bibliotecas Externas)
- `Servo.h`
- `Wire.h`
- `EEPROM.h`
- `math.h`
- `avr/wdt.h`, `avr/io.h`, `avr/pgmspace.h`

## 3. Recursos Embarcados da Versão v16.0 (Nível 2 + Biruta AS5600)

1. **Sensores & Fusão 3D:**
   - `MPU6050` a `50 Hz`: calcula `rollDeg`, `pitchDeg` e taxa `gyroZDps`; estima a força do vento em nós via modelo VPP calibrado do casco de 38 cm.
   - `QMC5883L`/`HMC5883L` a `20 Hz`: aplica calibração Hard/Soft-Iron, cancelamento harmônico da interferência magnética do ímã da biruta, compensação de inclinação 3D (`roll`/`pitch`) e fusão complementar circular com `gyroZ`.
   - `AS5600` a `20 Hz`: lê o ângulo do vento aparente (`AWA`) através do convés sem furos e reporta o estado do ímã (`AUSENTE`, `IDEAL`, `FRACO`, `FORTE`).
2. **Camadas Assistivas Contínuas:**
   - **Auto-Gust:** Alivia a escota proporcionalmente quando `|rollDeg| > limiteGustDeg` (padrão `22°`, antes dos `24,0°` de imersão da escotilha) com recuperação suave.
   - **Auto-Vela:** Posiciona a vela pela curva polar (`0..45°=240`, `90°=135`, `135°=65`, `180°=15`).
3. **Modos Autônomos & Manobras:**
   - **Heading Hold (`MODO_RUMO`) & Wind Hold (`MODO_VENTO`):** Controlador PD+I anti-windup no leme.
   - **Auto-Tack:** Máquina de estados não-bloqueante em 3 estágios (~3,5 s) para cambada/jaibe coordenado.
   - **Sequenciador de Missões Nível 2 (`MODO_MISSAO`):** Executa até 6 pernas cronometradas (`Rumo`, `Vento` ou `Pairar`) com suporte a `Loop` e cálculo contínuo de *Dead-Reckoning* para Failsafe RTH opcional.

## 4. Mapa de Pinos e Constantes Principais

| Constante / Pino | Valor Padrão | Descrição |
| :--- | :--- | :--- |
| `A4` / `A5` | I2C `100 kHz` | Barramento compartilhado `MPU6050` + `QMC5883L` + `AS5600` |
| `tensaoRefInterna` | `1.100` | Tensão real do bandgap interno (1.00–1.20V) calibrável com multímetro |
| `cfg.limiteGustDeg` | `22°` | Limiar de adernamento para alívio automático de rajada (EEPROM) |
| `cfg.kpX10` / `cfg.kdX10` | `18` / `12` | Ganhos do piloto automático (`Kp = 1.8`, `Kd = 1.2`, EEPROM) |
| `intervaloFailsafe` | `5000` ms | Tempo sem pacote válido para ativar segurança |
| `intervaloPasso` | `12` ms | Período de interpolação dos servos |
| `offSetLeme` | `10` | Offset mecânico do centro do leme |
