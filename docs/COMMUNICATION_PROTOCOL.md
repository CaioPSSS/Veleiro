# Especificação do Protocolo de Comunicação: Veleiro RC (v15.0 / App v3.0)

## 1. Visão Geral
Este documento descreve o protocolo serial binário half-duplex sincronizado utilizado entre o aplicativo Android (**Controle Veleiro v3.0**) e o micro-veleiro RC (**Firmware v15.0**) através de módulos transceptores HC-12 em 433 MHz a 9600 bps (8N1).

## 2. Camada Física e Controle de Fluxo Half-Duplex
- **Módulo de Rádio:** HC-12 (433 MHz, FU3 padrão).
- **UART:** 9600 bps, 8N1 (*Hardware Serial* `D0`/`D1` no Arduino; USB OTG CH340/CP2102 no Android).
- **Rate-Limiter no App (20 Hz):** O aplicativo limita os envios a no máximo 1 pacote a cada **50 ms** (`MIN_TX_INTERVAL_MS = 50L`), eliminando o afogamento do buffer do HC-12 durante arrasto contínuo de sliders ou *auto-center*.
- **Polling Sincronizado (Zero Colisão):** A cada **2,5 segundos**, o aplicativo envia um comando com a flag `0x02` ativada e abre uma janela silenciosa de **60 ms** (`HALF_DUPLEX_GUARD_MS`) aguardando a resposta do barco. O barco aguarda **6 ms** (*turnaround*) após receber o pacote completo e transmite os 4 bytes de telemetria dentro dessa janela livre.

## 3. Pacote de Comando (TX: Android → Veleiro, 5 bytes)

| Byte | Descrição | Valor / Intervalo |
| :--- | :--- | :--- |
| `0` | Header | `0xC0` |
| `1` | Ângulo do Leme (já somado ao Trim digital) | `0–255` (Centro exato = `128`) |
| `2` | Tensão da Vela | `0–255` (`0` = totalmente solta, `255` = caçada) |
| `3` | Bitmask de Flags | `bit 0 (0x01)`: Luzes ON/OFF<br>`bit 1 (0x02)`: Solicita telemetria sincronizada |
| `4` | Checksum | `(0xC0 + Leme + Vela + Flags) & 0xFF` |

**Exemplo:** `C0 80 00 03 43` (Centro `128 = 0x80`, vela solta `0`, luzes ON + pedido de telemetria `0x03`, Checksum `0x43`).

## 4. Pacote de Telemetria (RX: Veleiro → Android, 4 bytes)

Enviado em resposta imediata (+6 ms) à flag `0x02` ou autonomamente em fallback a cada 5 s caso o canal esteja ocioso.

| Byte | Descrição | Valor / Intervalo |
| :--- | :--- | :--- |
| `0` | Header | `0xC1` |
| `1` | `StatusHex` (Flags + Qualidade Uplink) | **Bits 0–3 (Flags):**<br>`0x01`: Bateria Crítica (`< 7.1V`)<br>`0x02`: Bateria Perigo (`< 7.0V`)<br>`0x04`: Reset por Watchdog detectado no boot<br>`0x08`: Failsafe ocorreu desde o boot<br>**Bits 4–7:** Contador de comandos válidos recebidos na janela (`0–15`) |
| `2` | Tensão da Bateria Normalizada | `0–255` (Faixa linear de `6.5V` a `8.4V`) |
| `3` | Checksum | `(0xC1 + StatusHex + BatByte) & 0xFF` |

**Fórmula de Decodificação no App:**
$$V_{\text{bat}} = 6.5 + \left(\frac{\text{BatByte}}{255.0}\right) \cdot (8.4 - 6.5)$$

## 5. Diagrama de Sequência Sincronizado

```mermaid
sequenceDiagram
    participant Android as App Android v3.0
    participant HC12 as Módulos HC-12 (433MHz)
    participant Arduino as Veleiro v15.0

    loop Controle Proporcional (<= 20Hz) & Heartbeat (5Hz)
        Android->>HC12: Cmd 5B [0xC0, Leme+Trim, Vela, Flags, Chk]
        HC12->>Arduino: Hardware Serial D0
    end

    loop Polling Sincronizado (A cada 2.5s)
        Android->>HC12: Cmd 5B com bit 0x02 (Reserva janela 60ms)
        HC12->>Arduino: Recebe pacote válido
        Note over Arduino: Aguarda 6ms turnaround
        Arduino->>HC12: Tel 4B [0xC1, Uplink|Flags, BatByte, Chk]
        HC12->>Android: Encaminha via USB Serial (< 35ms round-trip)
        Android-->>Android: Atualiza Bateria, Uplink & Link RF OK
    end

    alt > 5s sem comando válido no Barco
        Arduino-->>Arduino: Failsafe (Leme 128, Vela 0, LEDs ON)
    end
    alt > 8s sem telemetria no App
        Android-->>Android: Alerta Visual + Voz TTS "Sinal de rádio perdido"
    end
```

## 6. Validação e Mapeamento Físico

- **Timeout Serial no Barco:** 50 ms para descartar pacotes truncados e re-sync imediato em `0xC0`.
- **Mapeamento do Leme:** `limiteInfLeme + ((byteLeme * (limiteSupLeme - limiteInfLeme) + 127) / 255)` garante simetria exata: `byteLeme = 128 -> 90° + offSetLeme (10°) = 100°`.
- **Mapeamento da Vela:** Lookup Table de cosseno (45° a 135°).
