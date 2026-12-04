# Documentação do Aplicativo Android - Controle Veleiro (v4.0)

## 1. Visão Geral
O aplicativo **Controle Veleiro v4.0** é a estação de controle em terra (GCS) em Kotlin para Android, comunicando via USB OTG (CH340 / CP2102) com o módulo HC-12 (433 MHz) usando o Protocolo Sincronizado v2.0 (com fallback automático para v1.0).

- **Orientação:** Paisagem fixa (*Landscape*), `FLAG_KEEP_SCREEN_ON`, layout tático em 3 colunas.
- **Comunicação Sincronizada:** Rate-limiter de **20 Hz** (`50 ms`), heartbeat **5 Hz** (`200 ms`), polling de telemetria a cada **1,0 s** com guarda half-duplex de **85 ms**, e fila confiável de comandos `0xC2` com confirmação por `SeqId` (`lastAckSeq`).

## 2. Recursos Implementados na Versão v4.0

1. **Instrumento Cockpit Naval (`NavalCockpitView`):**
   - Rosa dos ventos giratória com proa digital (`000°`), silhueta central mostrando ângulo real da retranca e da pá do leme, ponteiro de vento aparente (`AWA`), vento real (`TWD`), cone da zona morta (`±45°`), marcador de alvo do piloto e clinômetro inferior com aviso crítico em `±24°` e nós de vento estimados.
2. **Pílulas de Status dos Sensores ao Vivo:**
   - Indicadores `IMU`, `MAG` e `VENTO` na barra superior (incluindo cor de diagnóstico do ímã do `AS5600`: verde = ideal, âmbar = fraco/forte, vermelho = ausente).
3. **Assistências e Modos de Piloto:**
   - Switches **Auto-Vela** (curva polar contínua) e **Anti-Rajada** (alívio automático antes da imersão da escotilha).
   - Seleção rápida **`MANUAL`**, **`🧭 RUMO`** e **`💨 VENTO`** com ajuste de alvo `-10° / -2° / TRAVAR / +2° / +10°` e **Override Manual Instantâneo** ao tocar no slider do leme.
   - Botões 1-toque **`◀ BORDO BB`** e **`BORDO EB ▶`** (*Auto-Tack*).
4. **Diálogo `🎯 Missões Autônomas Nível 2 & Radar`:**
   - `DeadReckoningRadarView` ao vivo com origem HOME `(0,0)` e rastro estimado.
   - Presets prontos (*Patrulha*, *Barla-Sota*, *Triângulo*), editor de até 6 pernas, `Repetir Loop` e switch `FS: Volta DR`.
5. **Diálogo `🧭 Calibração, Sensores & Vento`:**
   - Diagnóstico detalhado dos sensores e força do ímã do `AS5600`, ajuste de `TWD` manual, limiar Anti-Rajada, calibração 1-toque (`Nivelar IMU`, `Zerar Biruta`), calibração 360° da bússola e cancelamento harmônico da biruta, inversão de eixos e sintonia `Kp`/`Kd` gravados na EEPROM do barco.
