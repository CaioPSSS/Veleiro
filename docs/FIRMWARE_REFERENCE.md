# Referência do Firmware - Veleiro RC (v15.0)

## 1. Visão Geral do Firmware
Este documento descreve o funcionamento do firmware **Veleiro.ino v15.0** para o micro-veleiro RC de 38 cm:
- **Plataforma:** Arduino Pro Mini / Nano (ATmega328P 16MHz)
- **Comunicação:** HC-12 em 433 MHz via Hardware Serial (`D0`/`D1`) com protocolo half-duplex sincronizado
- **Segurança Ativa:** Proteção contra bootloop de Watchdog na seção `.init3`, Watchdog Timer de 2s, timeout de recepção serial (50ms), pré-posicionamento de servos antes do `attach()` e failsafe automático de 5s
- **Gestão de Bateria:** Amostragem contínua a cada 500ms (sem descarte de amostras), calibração fina de referência interna (`tensaoRefInterna`), média aparada de 5 amostras + filtro EMA ($\alpha = 0.30$)

## 2. Dependências
- `Servo.h`
- `math.h`
- `avr/wdt.h`
- `avr/io.h`

## 3. Melhorias Críticas da Versão v15.0 (Pós-Auditoria)

1. **Proteção `.init3` contra Bootloop de Watchdog:** Em bootloaders antigos do Arduino Nano (*Old Bootloader*), um reset do WDT deixava o bit `WDRF` e o WDT ligados com timeout de 15 ms, travando a placa em loop infinito. A rotina `get_mcusr()` na seção `.init3` lê e zera `MCUSR` e desabilita o WDT nos primeiros ciclos da CPU, registrando `resetPorWatchdog` para reporte na telemetria (`bit 2` de `statusHex`).
2. **Eliminação do Tranco Inicial dos Servos:** A `tabelaVela[256]` e os ângulos seguros (`anguloFisicoLeme = 90`, `byteFisicoVela = 0`) são pré-carregados com `servo.write()` **antes** de `servo.attach()`, impedindo o pico inicial para 90° sem offset.
3. **Centro Simétrico do Leme em `128`:** O cálculo inteiro arredondado mapeia `byteLeme = 128` exatamente para `90° + offSetLeme`.
4. **Correção do Amostrador da Bateria:** Corrigido o desvio condicional que descartava 1 a cada 6 leituras, além de reduzir o intervalo para 500 ms (atualização completa da média aparada + EMA a cada 2,5 s) e adicionar `tensaoRefInterna = 1.100` para calibração com multímetro.
5. **Telemetria Half-Duplex Sincronizada:** Ao receber o bit `0x02` no byte de flags do comando `0xC0`, o barco agenda o envio da telemetria `0xC1` para `+6 ms` (*turnaround*), respondendo na janela silenciosa aberta pelo App Android (0% de colisão RF), mantendo fallback autônomo de 5 s e separando o ciclo visual do *Navigator's Sweep* (`intervaloSweep = 5000 ms`).

## 4. Mapa de Pinos e Constantes Principais

| Constante | Valor Padrão | Descrição |
| :--- | :--- | :--- |
| `tensaoRefInterna` | `1.100` | Tensão real do bandgap interno (1.00–1.20V) calibrável com multímetro |
| `intervaloBateria` | `500` ms | Amostragem ADC (janela de 5 amostras = 2,5 s) |
| `atrasoTurnaroundMs` | `6` ms | Atraso após RX completo para resposta half-duplex limpa |
| `intervaloPingFallback` | `5000` ms | Envio autônomo caso o app não solicite telemetria |
| `intervaloSweep` | `5000` ms | Disparo da coreografia *Navigator's Sweep* |
| `intervaloFailsafe` | `5000` ms | Tempo sem pacote válido para ativar segurança |
| `intervaloPasso` | `12` ms | Período de interpolação dos servos |
| `passoLeme` / `passoVela` | `2` / `1` | Velocidades desacopladas de atuação |
| `offSetLeme` | `10` | Offset mecânico do centro do leme |
