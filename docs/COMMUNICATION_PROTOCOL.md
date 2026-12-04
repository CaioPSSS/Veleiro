# Especificação do Protocolo de Comunicação: Veleiro RC (v16.0 / App v4.0 — Protocolo v2.0)

## 1. Visão Geral
Este documento descreve o protocolo serial binário half-duplex sincronizado utilizado entre o aplicativo Android (**Controle Veleiro v4.0**) e o micro-veleiro RC (**Firmware v16.0**) através de módulos transceptores HC-12 em 433 MHz a 9600 bps (8N1).

O firmware v16.0 mantém **retrocompatibilidade total** com o protocolo v1.0 (`0xC0`/`0xC1`) e adiciona os quadros estendidos do **Protocolo v2.0** (`0xC4`, `0xC2` e `0xC3`).

## 2. Camada Física e Controle de Fluxo Half-Duplex
- **Módulo de Rádio:** HC-12 (433 MHz, FU3 padrão).
- **UART:** 9600 bps, 8N1 (*Hardware Serial* `D0`/`D1` no Arduino; USB OTG CH340/CP2102 no Android).
- **Rate-Limiter no App (20 Hz):** No máximo 1 pacote a cada **50 ms** (`MIN_TX_INTERVAL_MS = 50L`), com heartbeat a cada **200 ms**.
- **Polling Sincronizado (Zero Colisão):** A cada **1,0 s** (v2.0), o aplicativo envia `0xC4` com o bit `0x20` ativado e abre uma janela silenciosa de **85 ms** (`HALF_DUPLEX_GUARD_MS`) aguardando os 15 bytes de telemetria `0xC3` (o barco responde após **6 ms** de *turnaround*).

## 3. Pacote de Comando Estendido `0xC4` (TX: Android → Veleiro, 7 bytes)

| Byte | Descrição | Valor / Intervalo |
| :--- | :--- | :--- |
| `0` | Header | `0xC4` |
| `1` | `LemeCmd` (com Trim) | `0–255` (Centro exato = `128`) |
| `2` | `VelaCmd` | `0–255` (`0` = solta, `255` = caçada) |
| `3` | `ModeFlags` | `bits 0..1`: Modo (`0=Manual`, `1=Rumo`, `2=Vento`, `3=Missão`)<br>`bit 2 (0x04)`: `AutoVela` ON<br>`bit 3 (0x08)`: `AutoGust` ON<br>`bit 4 (0x10)`: `LedOn` ON<br>`bit 5 (0x20)`: Solicita telemetria `0xC3`<br>`bit 6 (0x40)`: `FailsafeRTH` (`0=Pairar`, `1=Retorno DR`) |
| `4..5` | `TargetAngle` (`int16` LE) | `0..359°` (Rumo) ou `-180..+180°` (Vento) |
| `6` | Checksum | Soma `B0..B5 & 0xFF` |

## 4. Pacote de Configuração / Calibração / Missão `0xC2` (TX: 8 bytes)

Enviado sob demanda com retransmissão automática até que `LastAckSeq` (nibble alto de `B13` no `0xC3`) confirme o `SeqId`.

| Byte | Descrição | Detalhes |
| :--- | :--- | :--- |
| `0` | Header | `0xC2` |
| `1` | `SubCmd` | `0x01`: Vento Manual (`TWD`), Limite Rajada (`12..35°`) e Máscara de Eixos<br>`0x02`: Acionar Cambada/Jaibe (`Auto-Tack`)<br>`0x03`: Calibração Instantânea (`1=IMU 0°`, `2=Biruta 0°`, `3=Ambos`, `4=Fábrica`)<br>`0x04`: Calibração 360° (`1/2=Bússola`, `3/4=Harmônica Biruta`, `0=Cancelar`)<br>`0x05`: Sintonia PID (`Kp*10`, `Kd*10`) & Offset Norte Magnético<br>`0x06`: Upload de Perna de Missão (`legIdx \| total<<4`, `tipo`, `ângulo`, `duração s`)<br>`0x07`: Controle de Missão (`0=Abortar`, `1=Iniciar`, `2=Pausar`, `3=Zerar DR`) |
| `2..5` | `P0..P3` | Parâmetros específicos do `SubCmd` |
| `6` | `SeqId` | `1..15` |
| `7` | Checksum | Soma `B0..B6 & 0xFF` |

## 5. Pacote de Telemetria Estendida `0xC3` (RX: Veleiro → Android, 15 bytes)

| Byte | Descrição | Detalhes |
| :--- | :--- | :--- |
| `0` | Header | `0xC3` |
| `1` | `StatusSys` | `bits 4..7`: Uplink (`0–15`) \| `bits 0..3`: `BatCrit`, `BatPerigo`, `WDT`, `Failsafe` |
| `2` | `SensorFlags` | `bit 0`: MPU6050 \| `bit 1`: Bússola \| `bit 2`: AS5600<br>`bits 3..4`: Ímã AS5600 (`0=Ausente`, `1=Ideal`, `2=Fraco`, `3=Forte`)<br>`bit 5`: `AutoGust` aliviando agora \| `bits 6..7`: Modo ativo (`0..3`) |
| `3` | `BatByte` | `0–255` (`6.50V` a `8.40V`) |
| `4..5` | `HeadingDeg10` (`uint16` LE) | `0..3599` (`0.0°` a `359.9°`) |
| `6` | `RollX2` (`int8`) | `-127..+127` (`-63.5°` a `+63.5°`, passo `0.5°`) |
| `7` | `PitchX2` (`int8`) | `-127..+127` (`-63.5°` a `+63.5°`, passo `0.5°`) |
| `8..9` | `AwaDeg` (`int16` LE) | `-180..+180°` (Biruta `AS5600` ou vento virtual `TWD - Heading`) |
| `10` | `WindKnotsX2` (`uint8`) | `0..60` (`0.0` a `30.0 nós` estimados pelo VPP) |
| `11` | `LemeRealByte` | `0–255` (posição efetiva enviada ao servo do leme) |
| `12` | `VelaRealByte` | `0–255` (posição efetiva enviada ao servo da vela) |
| `13` | `LegAndAck` | `bits 0..3`: Perna ativa (`1..6`, `14=RTH`, `15=Calibração`) \| `bits 4..7`: `LastAckSeq` |
| `14` | Checksum | Soma `B0..B13 & 0xFF` |

## 6. Protocolo Legado (v1.0 — `0xC0` / `0xC1`)
Permanece suportado pelo firmware v16.0 caso o barco receba comandos de 5 bytes `0xC0`, respondendo com 4 bytes `0xC1` (`[0xC1, StatusHex, BatByte, Checksum]`). Da mesma forma, o App v4.0 detecta `0xC1` e entra automaticamente em modo legado de controle manual.
