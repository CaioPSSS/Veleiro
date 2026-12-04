# Registro de Troubleshooting e Decisões Técnicas

Este documento consolida as decisões históricas, os achados da auditoria completa e o guia de diagnóstico rápido do micro-veleiro RC de 38 cm.

## 1. Histórico de Decisões Técnicas

### a. SoftwareSerial → Hardware Serial (D0/D1)
- Eliminação total de *jitter* nos servos ao migrar para UART nativa de hardware com resistor de 1 kΩ na linha RX.

### b. Cola Quente → Tubos de Silicone nas Retrancas
- Luvas de silicone (DI 3 mm em bambu DE 4 mm) mantêm ~370 gf de atrito estático sem amolecer ao sol.

### c. Cabo Interno na Bujona → Estai de Proa Independente + Adriça Externa
- Pivô da retranca atrás do estai de proa para rotação livre da bujona em ambos os bordos.

### d. Firmware v15.0 & App v3.0 (Pós-Auditoria Completa)
- **WDT Safe Boot (`.init3`):** Evita bootloop de 15 ms em clones de Arduino Nano com *Old Bootloader*.
- **Rate-Limiter 20 Hz + Polling Sincronizado (`0x02`):** Reduz colisões half-duplex de ~95% (durante arrasto de slider) para ~0%.
- **Monitor de Link RF + TTS + Trim + Presets:** Elimina a falsa sensação de conexão quando apenas o USB OTG está plugado e adiciona ferramentas táticas de regata.
- **Pré-carregamento de Servos + Centro `128`:** Elimina trancos mecânicos na energização e garante centro geométrico exato.

### e. Vedação Dianteira, Pressão Térmica e Lubrificação do Leme
- **Vaselina Pura Reprovada:** Derrete entre 37 °C e 48 °C sob sol no convés vermelho escuro; substituída por **Graxa de Silicone Dielétrica NLGI #2 ou Graxa Náutica com PTFE** injetada por seringa + cânula flexível de cateter por baixo da popa (com a frente aberta).
- **Casco Contínuo & Pressurização Solar (+10,2 kPa):** Uso obrigatório de moldura externa colada por cima do convés (`70 × 42 mm`) com aba-gaveta em "L" + 2 prisioneiros invertidos M2.5 com porcas manuais + gaxeta de silicone moldada + membrana respirável hidrofóbica ePTFE na tampa de estibordo, e sub-placa com capuz de silicone IP67 na chave de bombordo (cortando `+Bateria` antes do divisor `100k/10k`).

## 2. Checklist de Pendências Físicas Restantes

- [ ] **Fiação da Chave Geral:** Garantir corte no `+Bateria` *antes* dos dois Bucks e *antes* do divisor `100k/10k`.
- [ ] **Fechamento Estanque Bombordo (`27 × 25 mm`):** Colar sub-placa `19,2 × 13,0 mm` + instalar chave KCD11 com capuz de silicone IP67.
- [ ] **Escotilha Dianteira Estibordo (`58 × 28 mm`):** Montar na bancada e colar por cima a moldura `70 × 42 mm` com aba-gaveta em "L", 2 prisioneiros M2.5, gaxeta de silicone, tampa `66 × 39 mm` com membrana ePTFE e 2 porcas manuais.
- [ ] **Tubo do Leme (Popa):** Injetar 0,3–0,6 mL de Graxa de Silicone NLGI #2 / Graxa Náutica PTFE por baixo (com tampa dianteira aberta) + instalar anel raspador externo.
- [ ] **Blindagem do Bastão TX USB OTG:** Adicionar capacitor `100–470 µF` no HC-12 e proteger mecanicamente a mola e os fios.
- [ ] **Calibração ADC & Teste Final em Água:** Aferir tensão real da LiPo 2S com multímetro, ajustar `tensaoRefInterna` se necessário, testar imersão/adernamento estático e alcance RF de 50–100 m.

## 3. Guia de Diagnóstico Rápido

| Sintoma | Causa Provável | Solução |
| :--- | :--- | :--- |
| **App mostra `USB OK • AGUARDANDO RF`** | Barco desligado ou HC-12 sem alimentação | Ligar chave de bombordo e checar 5V no HC-12 |
| **App muda para `SEM SINAL RF!`** | Barco fora de alcance ou queda de bateria | Aproximar, verificar antena do mastro e bastão TX |
| **App indica `WDT!` no rodapé** | Microcontrolador reiniciou por Watchdog | Checar ruído/queda de tensão no rail 5V e soldas |
| **Leitura de Volts deslocada** | Tolerância ±9% da ref. interna 1.1V | Medir bateria com multímetro e ajustar `tensaoRefInterna` |
| **Água ou bolhas no tubo do leme** | Graxa insuficiente ou vaselina derretida | Purgar e injetar Graxa de Silicone NLGI #2 / Náutica PTFE |
| **LEDs em strobe contínuo (10 Hz)** | Bateria abaixo de 7.0V | Trazer o barco imediatamente e recarregar a LiPo 2S |
| **Pílula `IMU`/`MAG`/`VENTO` cinza no App** | Sensor ainda não instalado ou fio `SDA`/`SCL` solto | Firmware v16.0 opera normalmente em fallback; checar `A4`/`A5` e alimentação |
| **Pílula `VENTO` âmbar/vermelha (`FRACO`/`FORTE`/`AUSENTE`)** | Ímã do `AS5600` não é diametral ou distância fora da faixa | Usar ímã diametral 6×2 mm / 8×2 mm e ajustar espaçamento sob o convés |
| **Piloto vira para o lado oposto ou `Roll` invertido** | Orientação física da plaquinha `MPU6050`/`QMC5883L` | Ajustar checkboxes em `🧭 CALIBRAR` → `Eixos & Sintonia` e salvar na EEPROM |
