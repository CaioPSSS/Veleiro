# Documentação do Aplicativo Android - Controle Veleiro (v3.0)

## 1. Visão Geral
O aplicativo **Controle Veleiro v3.0** é a estação de controle em terra (GCS) em Kotlin para Android, comunicando via USB OTG (CH340 / CP2102) com o módulo HC-12 (433 MHz).

- **Orientação:** Paisagem fixa (*Landscape*), com `Toolbar` oculta para máximo aproveitamento vertical e `FLAG_KEEP_SCREEN_ON` ativo durante a pilotagem.
- **Tema:** Escuro de Alto Contraste (*Outdoor High-Contrast*).
- **Comunicação Sincronizada:** Rate-limiter de no máximo **20 Hz** (50 ms) + heartbeat a cada 200 ms + polling de telemetria a cada 2,5 s com janela de silêncio de 60 ms.

## 2. Recursos Implementados na Versão v3.0

1. **Rate-Limiter Inteligente (20 Hz):** Impede que eventos de toque contínuo (60–120 Hz) ou o `ValueAnimator` saturem o link de 9600 bps, eliminando o atraso de buffer do HC-12.
2. **Monitor Real de Link RF (Watchdog na UI):**
   - `USB OFF` (vermelho): adaptador OTG desconectado.
   - `USB OK • AGUARDANDO RF` (âmbar): USB aberto, aguardando primeira resposta `0xC1` do veleiro.
   - `LINK RF OK` (verde): telemetria recebida há menos de 8 segundos.
   - `SEM SINAL RF!` (vermelho): > 8 segundos sem telemetria `0xC1`, com alerta háptico e aviso por voz TTS.
3. **Controles Táticos de Pilotagem:**
   - **Presets de Vela:** Botões de toque único para `ORÇA (235)`, `TRAVÉS (135)` e `POPA (15)`.
   - **Auto-Centro Chaveável:** Permite desligar o retorno automático do leme para manter ângulo de compensação contínuo em pernas longas.
   - **Trim Digital Fino (`±30`):** Botões `◀ -` / `+ ▶` (passo ±2) e toque para zerar, persistido automaticamente em `SharedPreferences`.
4. **Telemetria Estendida e Voz Náutica (TTS pt-BR):**
   - Exibe tensão da bateria, nível de alerta (`EXCELENTE`, `NOMINAL`, `ALERTA`, `CRÍTICO`, `PERIGO <7.0V`), idade do último pacote, qualidade de uplink vista pelo barco (`0..15/15`) e flags de `WDT` / `FS`.
   - Síntese de voz (`🔊` / `🔇` na barra superior, persistido em `SharedPreferences`) para alertas críticos de bateria, perda de RF e reset por Watchdog.
