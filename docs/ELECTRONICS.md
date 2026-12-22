# Documentação do Sistema Elétrico e Eletrônico

Este documento detalha o sistema elétrico e eletrônico auditado do micro-veleiro RC, incluindo o esquema de alimentação correto para bateria LiPo fixa, pinagem do microcontrolador, telemetria, link RF e proteção do bastão transmissor.

## 1. Diagrama de Blocos do Sistema

```mermaid
flowchart TD
    Bateria[Bateria LiPo 2S Fixa <br> 7.4V - 8.4V + Cabo JST-XH Carga]
    Chave[Chave Gangorra KCD11 c/ Capuz IP67 <br> Corta +Bateria ANTES de tudo]

    Buck1[Conversor Buck 1 <br> Saída: 6.0V / Potência]
    Buck2[Conversor Buck 2 <br> Saída: 5.0V / Sinal]

    Arduino[Arduino Nano / Pro Mini <br> ATmega328P]
    HC12[Módulo de Rádio <br> HC-12 433MHz]
    Divisor[Divisor 100kΩ / 10kΩ <br> + Cap 100nF em A0]

    Servos[Barramento de Servos <br> Vela MG996R + Leme]
    LEDB[LED Bombordo <br> Vermelho / R: 200Ω]
    LEDE[LED Estibordo <br> Verde / R: 150Ω]
    LEDA[LED Alcançado <br> Branco / R: 150Ω]

    Bateria ==> Chave
    Chave ==> Buck1
    Chave ==> Buck2
    Chave --> Divisor

    Buck1 == 6.0V ==> Servos
    Buck2 == 5.0V ==> Arduino
    Buck2 == 5.0V ==> HC12
    Buck2 == 5.0V ==> LEDB
    Buck2 == 5.0V ==> LEDE
    Buck2 == 5.0V ==> LEDA

    Divisor -- ADC A0 --> Arduino
    Arduino -- D0/D1 <br> UART com resistor 1kΩ RX --> HC12
    Arduino -- D2 --> LEDB
    Arduino -- D3 --> LEDE
    Arduino -- D4 --> LEDA
    Arduino -- D9 PWM --> Servos
    Arduino -- D10 PWM --> Servos
    Arduino <-- "I2C A4/A5 (3.3V pull-up)" --> MPU6050["MPU6050 (0x68)<br/>Roll / Pitch / GyroZ"]
    Arduino <-- "I2C A4/A5" --> QMC5883L["QMC5883L (0x0D)<br/>Bússola 3D no Bico da Proa"]
    Arduino <-- "I2C A4/A5" --> AS5600["AS5600 (0x36)<br/>Biruta Sem Furo (Sob Convés)"]
```

## 2. Microcontrolador

Unidade central: **Arduino Nano ou Pro Mini** (ATmega328P, 5V, 16MHz).

| Pino | Função | Componente | Notas |
| :--- | :--- | :--- | :--- |
| **A0** | ADC Bateria | Divisor 100k/10k + Cap 100nF | Ref. interna 1.1V (`tensaoRefInterna` calibrável) |
| **A4 (SDA)** | I2C Dados | MPU6050 + QMC5883L + AS5600 | Pull-up fraco interno mantido (grampeado em ~3,4V pelos 4,7kΩ 3,3V dos módulos) |
| **A5 (SCL)** | I2C Clock | MPU6050 + QMC5883L + AS5600 | 100 kHz com `Wire.setWireTimeout(3000, true)` |
| **D0 (RX)** | UART RX | HC-12 | Resistor 1kΩ em série |
| **D1 (TX)** | UART TX | HC-12 | Direto |
| **D2** | LED Bombordo | LED Vermelho | R=200Ω, ~15mA |
| **D3** | LED Estibordo | LED Verde | R=150Ω, ~12mA |
| **D4** | LED Alcançado | LED Branco | R=150Ω, ~12mA |
| **D9** | PWM Servo | Servo Leme | Centro calibrado `90° + offSetLeme (10°)` |
| **D10** | PWM Servo | Servo Vela MG996R | Alto torque, Lookup Table cosseno em `PROGMEM` |

## 3. Alimentação Dual-Buck e Regra Crítica da Chave Geral (LiPo Fixa)

> [!CAUTION]
> Como a bateria LiPo 2S permanece **fixa dentro do casco**, a chave geral de bombordo **DEVE** ser ligada no polo positivo (`+`) da bateria **antes** da entrada dos dois conversores Buck **e também antes** do divisor resistivo `100kΩ / 10kΩ`. Se o divisor permanecer ligado direto na bateria com a chave desligada, ele cria um dreno parasita contínuo de ~73 µA (~53 mAh/mês) que pode descarregar irreversivelmente a LiPo em repouso prolongado.

- **Buck 1 (Potência):** Entrada 7.4–8.4V → Saída **6.0V** estável para os servos.
- **Buck 2 (Sinal):** Entrada 7.4–8.4V → Saída **5.0V** estável para Arduino, HC-12 e LEDs.
- **Terra Comum (GND):** Bateria, Buck 1 e Buck 2 compartilham o mesmo GND.

## 4. Monitoramento de Bateria (ADC)

- **Divisor de Tensão:** `R1 = 100kΩ` (pós-chave para `A0`), `R2 = 10kΩ` (`A0` para `GND`).
- **Capacitor Recomendado:** `100 nF` cerâmico entre `A0` e `GND` para reduzir ruído de chaveamento sem afetar a taxa de 2 Hz do ADC.
- **Referência do ADC:** `INTERNAL` (Bandgap ~1.1V). Como a tolerância de fábrica do ATmega328P varia de 1,0V a 1,2V (±9%, até ±0,60 V de erro na escala 2S), o firmware v15.0 expõe a constante `tensaoRefInterna` para calibração fina com multímetro.

## 5. Módulo de Rádio HC-12 (Barco e Bastão TX)

- **Frequência / Taxa:** Banda ISM 433 MHz, UART 9600 bps 8N1 via *Hardware Serial* (`D0`/`D1`).
- **Antena do Barco:** Cabo coaxial `RG174` (55 cm) até o topo do mastro com a mola helicoidal original de 433 MHz do HC-12. Margem estimada em modelo *Two-Ray* sobre água: **+49,2 dB a 50 m** e **+37,1 dB a 100 m**.
  - *Melhoria Opcional:* Soldar um fio radial (*counterpoise*) de **16,4 cm** na malha do coaxial no topo do mastro descendo junto ao mastro (+3 dB de ganho líquido e eliminação de corrente de modo comum).
- **Bastão Transmissor USB OTG (Estação Terrestre):**
  - Recomenda-se instalar capacitor eletrolítico de **100 µF a 470 µF (10V+)** em paralelo com `VCC`/`GND` do módulo HC-12 para estabilizar picos de 100 mA durante TX via OTG.
  - Reforçar mecanicamente a solda da mola helicoidal na placa e substituir fita isolante/crepe e jumpers Dupont soltos por solda direta + termo-retrátil/caixa protetora para evitar desconexão ou curto por umidade à beira d'água.

## 6. LEDs de Navegação (COLREG)

- **Bombordo (Vermelho):** Pino D2, `R = 200Ω` (~15 mA).
- **Estibordo (Verde):** Pino D3, `R = 150Ω` (~12 mA).
- **Alcançado/Popa (Branco):** Pino D4, `R = 150Ω` (~12 mA).
- Consumo total máximo dos LEDs: ~39 mA.

## 7. Servomotores e Consumo

- **Leme:** Micro servo padrão (pino D9), deflexão de 55° a 125° (`+10°` offset). Torque hidrodinâmico máximo a 1,0 m/s calculado em ~98 gf·cm (0,10 kgf·cm, fator de segurança ~18× para micro servo de 1,8 kgf·cm).
- **Vela:** MG996R (pino D10), curso de 45° a 135° via Lookup Table de cosseno.

| Subsistema | Situação | Consumo Estimado |
| :--- | :--- | :--- |
| **Lógica/Sistema (5V)** | Repouso (Arduino + HC-12 s/ LEDs) | ~30 mA |
| **Sensores I2C (Nível 2)** | MPU6050 + QMC5883L + AS5600 | ~11 mA |
| **Iluminação** | 3 LEDs Ativos | ~39 mA |
| **Radiocomunicação** | Pico TX HC-12 | ~100 mA |
| **Servos (Vela + Leme)** | Operação média vento moderado (8 nós) | ~240 mA |
| **Servo de Vela** | Pico *Stall* MG996R | ~2500 mA |
| **Autonomia Típica (LiPo 2S 850 mAh até 7.0V)** | Vento moderado (8 nós) c/ Nível 2 | **~2,2 horas** |

## 8. Posicionamento Físico e Proteção do Barramento I2C (Nível 2)

- **Alimentação dos Módulos (Regra Crítica do `AS5600`):** Os módulos `GY-521 (MPU6050)` e `GY-271 (QMC5883L)` possuem regulador LDO 3,3 V onboard e são ligados em **`VCC = 5,0 V` (Buck 2)**. Já o módulo branco **`AS5600`** costuma vir com o jumper/resistor **`R1 = 0 Ω`** ligando `VCC` direto ao chip de 3,3 V (máx. 3,6 V) — por isso, **ligue o `VCC` do `AS5600` diretamente no pino `3V3` (`3.3 V`) do Arduino Nano** (`~1,5 mA` de consumo) e o pino **`DIR` no `GND`** (sentido horário positivo), mantendo `OUT`/`GPO` desconectados.
- **Proteção e Anti-Travamento I2C (`v16.1`):** O pull-up fraco interno (`~37 kΩ`) do ATmega328P permanece ativo para manter `A4`/`A5` em nível alto limpo quando nenhum sensor está conectado (Etapa 1: resposta `NACK` instantânea em `~0,1 ms`), enquanto, com `GY-521`/`GY-271` instalados, os pull-ups onboard de `4,7 kΩ` para `3,3 V` dominam o divisor e grampeiam o barramento em **`~3,40 V`** (`< 3,6 V` máx. dos chips). Além disso, `Wire.setWireTimeout(3000, true)` é chamado incondicionalmente (sem depender da macro `WIRE_HAS_TIMEOUT`, ausente no `Wire.h` do core AVR `1.8.x`).
- **Afastamento Magnético do `QMC5883L`:** Instalar o `QMC5883L` em `x ≈ 12–14 cm` da proa (afastado do servo da vela `MG996R` e também do ímã da biruta lá no bico da proa em `x ≈ 2,5 cm`) — e executar a calibração de 360° + cancelamento harmônico no App v4.0.
