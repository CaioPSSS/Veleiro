# 🛠️ Manual Técnico e Guia Paramétrico de Montagem — Veleiro RC Autônomo (380 mm)
> **Escopo Unificado:** Reforma Estanque Parte 4 (`IP67/IP68`) + Blindagem RF `433 MHz` + Automação Embarcada Nível 2 (`MPU6050` + `QMC5883L`) + Micro-Biruta Magnética Sem Furo (`AS5600`) + Calibração Completa (`Firmware v16.0` / `App v4.0`)

Este documento é o **manual de bancada definitivo** para finalizar a construção física, elétrica, mecânica e de calibração do micro-veleiro de `380,0 mm`. Todas as cotas estão parametrizadas em **milímetros (`mm`)** a partir da geometria real auditada do casco (`LOA = 380 mm`, `Boca = 102 mm`, `Deslocamento = 710 g`, `Borda Livre = 20,0 mm`), projetadas para execução artesanal com ferramentas manuais comuns (**sem necessidade de impressora 3D**).

---

## Sumário Executivo e "Ordem Ouro" das 7 Etapas

> [!IMPORTANT]
> **Regra nº 1 — Não pule nem inverta a ordem das etapas abaixo.**
> Cada etapa depende fisicamente de a anterior estar pronta (e de a seguinte *ainda não* ter fechado o acesso ou instalado peças frágeis externas):
> 1. **Fiação interna antes das tampas (Etapa 2 antes de 3 e 5):** Hoje os dois furos dianteiros (`27 × 25 mm` a bombordo e `58 × 28 mm` a estibordo) estão abertos. Isso permite trabalhar com pinça, vareta guia e iluminação cruzada pelas duas janelas antes de lacrar bombordo.
> 2. **Graxa do leme com estibordo aberto e proa lisa (Etapa 4 antes de 5 e 6):** Como o volume interno do casco é contínuo da popa à proa, injetar graxa no tubo do leme desloca ar para dentro. Com a escotilha de estibordo aberta, o ar escapa sem pressão ($\Delta P = 0$). Além disso, você precisará apoiar o barco **de cabeça para baixo** — se o pórtico e a biruta já estivessem colados na proa, seriam esmagados na mesa.
> 3. **Micro-biruta externa por último (Etapa 6):** Só é colada depois que todo o trabalho pesado de furação, lixamento, epóxi e inversão do casco terminou.

```mermaid
flowchart LR
    E1["ETAPA 1<br/>Software v16/v4<br/>+ Bastão TX RF"] --> E2["ETAPA 2<br/>Corte Chave 0 µA<br/>+ I2C (MPU/MAG/AS5600)<br/>(2 Furos Abertos)"]
    E2 --> E3["ETAPA 3<br/>Fechar Bombordo<br/>Sub-placa 34×32<br/>+ KCD11 IP67"]
    E3 --> E4["ETAPA 4<br/>Graxa Retrógrada<br/>Tubo do Leme<br/>(Casco Invertido)"]
    E4 --> E5["ETAPA 5<br/>Escotilha IP68<br/>Estibordo 70×42<br/>(Gaveta L + ePTFE)"]
    E5 --> E6["ETAPA 6<br/>Biruta Externa<br/>Pórtico Não-Mag +<br/>Contrapeso CG"]
    E6 --> E7["ETAPA 7<br/>Calibração EEPROM<br/>App v4.0 + Teste<br/>Imersão 30°"]
```

### Mapa Geral de Coordenadas Longitudinais (`Datum X = 0,0 mm` no Bico da Proa)

![Prancha 01/08 — Arranjo Geral Paramétrico e Cotas de Instalação](images/cad_01_arranjo_geral_casco.svg)

| Estação $X$ (da Proa) | Posição Transversal $Y$ | Cota Vertical $Z$ | Subsistema / Componente | Motivo Técnico da Posição |
| :---: | :---: | :---: | :--- | :--- |
| **`25,0 mm`** | `0,0 mm` (Centro) | Face inf. e sup. convés | **`AS5600` (interno) + Biruta (externa)** | `17 mm` à vante do estai de proa (`X = 42 mm`): vento limpo sem *upwash* e fora do raio da retranca da bujona |
| **`65,0 a 123,0 mm`** | `+17 a +45 mm` (EB) | Nível do convés | **Janela Estibordo (`58,0 × 28,0 mm`)** | Acesso à recarga `JST-XH` da LiPo 2S e porta USB do Nano; borda externa fica a `6 mm` da quina (submerge aos `24,0°`) |
| **`108,0 a 135,0 mm`** | `-19 a -44 mm` (BB) | Nível do convés | **Furo Bombordo (`27,0 × 25,0 mm`)** | Recebe a sub-placa `34,0 × 32,0 mm` e chave geral `KCD11` com capuz estanque IP67 |
| **`130,0 a 135,0 mm`** | `0,0 mm` (Centro) | Fundo/meia-altura | **Bússola `QMC5883L` (`GY-271`)** | Ponto ótimo magnético: a `~107 mm` do ímã da biruta e a `~80 mm` do motor do servo `MG996R` |
| **`152,0 a 160,0 mm`** | `0,0 mm` (Centro) | Fundo plano interno | **IMU `MPU6050` (`GY-521`)** | Próximo ao centro de gravidade/rotação do casco, reduzindo aceleração centrípeta parasita em marolas |
| **`173,0 mm`** | `0,0 mm` (Centro) | Convés até `+550 mm` | **Base do Mastro (`Mast Step`)** | Rake de `5°–6°` à ré; leva o coaxial `RG174`, mola `433 MHz` no topo e radial vertical de `164,0 mm` |
| **`196,0 a 236,0 mm`** | `0,0 mm` (Centro) | Berço central | **Servo da Vela `MG996R`** | **Zona de exclusão magnética (`R ≥ 65 mm`)**: motor DC com ímãs fortes e picos de corrente até `2,5 A` |
| **`355,0 mm`** | `0,0 mm` (Centro) | Tubo `L ≈ 30 mm` | **Madre do Leme + Anel Raspador** | Câmara traseira já selada; vedada por tampão hidrostático de graxa `NLGI #2` injetada por baixo |

---

## 0. Lista Consolidada de Materiais, Consumíveis e Ferramentas

### 0.1 Componentes Eletrônicos e Cabos
| Qtd | Item | Especificação Técnica Exigida | Função no Sistema |
| :---: | :--- | :--- | :--- |
| `1×` | **Módulo `MPU6050` (`GY-521`)** | Placa com regulador LDO `3,3 V` onboard, I2C `0x68` | Mede adernamento (`Roll`), arfagem (`Pitch`), taxa de giro (`GyroZ`) e força do vento VPP |
| `1×` | **Módulo `QMC5883L` (`GY-271`)** | Placa com LDO `3,3 V` onboard, I2C `0x0D` (ou clone `HMC5883L` `0x1E`, ambos suportados) | Bússola magnética 3D compensada por inclinação |
| `1×` | **Módulo `AS5600` (Placa Branca)** | Encoder Hall 12 bits (`0,088°`), I2C `0x36` (**alimentação máx. `3,6 V` via pino `3V3`!**) | Lê o ângulo do vento aparente (`AWA`) através da madeira balsa sem furo |
| `1×` | **Ímã de Neodímio Diametral Maciço** | Disco **maciço sem furo** `Ø 6,0 × 2,5 mm` (ou `Ø 6,0 × 2,0 mm`), **magnetização DIAMETRAL (`N|S` lateral)** | Colado **de topo** na base do eixo giratório (geralmente acompanha o módulo `AS5600`) |
| `1,5 m` | **Fio Flexível Fino Multicabo** | Bitola `AWG 28` ou `AWG 30` (silicone ou cabo flat colorido destacado em 4 vias) | Chicote I2C leve sem puxar ou torcer as plaquinhas |
| `1×` | **Capacitor Eletrolítico** | `100 µF` a `470 µF`, tensão nominal `10 V` ou `16 V` (radial compacto) | Reserva de corrente para picos de `100 mA` TX no bastão USB OTG |
| `1×` | **Capacitor Cerâmico** | `100 nF` (`código 104`), `25 V+` | Filtro passa-baixa analógico entre pino `A0` e `GND` (leitura limpa da LiPo) |
| `20 cm` | **Fio Esmaltado ou Isolado Fino** | Cobre `AWG 24–28`, cortado com **`164,0 mm`** livres | Radial (*counterpoise* $\lambda/4$) soldado na malha do coaxial no topo do mastro |

### 0.2 Materiais Mecânicos e Químicos de Vedação (Sem Impressora 3D)
- **Chapa plástica rígida transparente (`2,0 mm` de espessura, ~`15 × 15 cm`):** **Policarbonato compacto** (ideal: inquebrável ao furar!) ou **Acrílico cast / PVC rígido** (para a sub-placa de bombordo, colarinho assimétrico de estibordo, tiras da aba-gaveta em `"L"` e tampa transparente `66 × 39 mm`).
- **Chave gangorra mini `KCD11` (`19,2 × 13,0 mm`, 2 ou 3 terminais)** + **Capuz de Silicone Estanque IP67 para `KCD11`** (capa flexível moldada com saia perimetral).
- **Fixadores Inox (não magnéticos e inoxidáveis):**
  - `2×` Parafusos **Aço Inox A2 (304) ou Latão `M2.5 × 10 mm` de cabeça chata escareada**;
  - `2×` Porcas manuais **recartilhadas ou borboleta `M2.5` Inox** (para abrir/fechar com os dedos na beira do lago);
  - `2×` Arruelas macias de silicone/borracha `DI 2,5 mm × DE 6 mm`.
- **Membrana Respirável Hidrofóbica `ePTFE`:** `1×` disco adesivo `Ø 10 a 12 mm` (comum em vents de farol automotivo / caixas IP68 / patches Gore-Tex ou microfone à prova d'água de celular).
- **Lubrificante Hidrostático de Alta Temperatura:** **Graxa de Silicone Dielétrica pura `NLGI #2`** (ponto de gota `> 200 °C`) ou **Graxa Náutica Marítima com `PTFE`** (`> 190 °C`).
- **Kit de Injeção e Raspador do Leme:** `1×` seringa de `1 mL` (insulina sem agulha fixa) ou `3 mL` + `1×` **cateter intravenoso `20G` (rosa, `Ø ext 1,1 mm`) ou `22G` (azul, `Ø ext 0,9 mm`)** — usa-se **apenas o tubinho plástico flexível externo**, descartando a agulha metálica interna — + `2 mm` de tubo de silicone de modelismo (`DI 1,5 mm`) como anel raspador.
- **Kit da Micro-Biruta 100% Não-Magnética (`< 3,0 g` total):**
  - **Eixo vertical `Ø 1,4 a 1,5 mm × 23 mm` (OBRIGATORIAMENTE NÃO-MAGNÉTICO — PROIBIDO usar agulha de costura ou alfinete de aço!):** um pedaço reto de **fio rígido sólido de cobre `1,5 mm²` (`Ø 1,38 mm`)** desencapado, **arame duro de latão `Ø 1,5 mm`** ou **vareta cilíndrica de fibra de vidro/carbono `Ø 1,5 mm`**;
  - **Pórtico de duplo mancal:** recortes da mesma chapa plana de `2,0 mm` (`2×` travessas `18 × 10 mm` + calços laterais `4 × 10 mm`);
  - **Mancal axial de baixo atrito:** `1×` **micro-miçanga redonda de vidro liso (`Ø ~3,0 mm`, furo `~1,5–1,6 mm`)** (de bijuteria) ou anelzinho liso de tubo `PTFE`/carga de caneta;
  - **Centragem, aleta e contrapeso:** `1×` disquinho de plástico blister `Ø 6,0 × 0,5 mm`, `4 mm` de termo-retrátil `Ø 6 mm`, haste horizontal fina (`Ø 1,0 mm × 60 mm` de fibra/bambu), retalho de **`Tyvek®`** (`35 × 18 mm`) e `3 cm` de estanho de solda fino.
- **Adesivos e Preparação:** Resina **Epóxi bicomponente** (preferencialmente cura 15–60 min para melhor ancoragem, evitando epóxi 5 min quebradiço em juntas críticas), **Silicone de cura neutra** (oxímico — não oxida cobre/latão como o acético com cheiro de vinagre!), **Cianoacrilato** (uso restrito a travamento prévio longe de peças transparentes), **Filme PVC de cozinha**, **Álcool Isopropílico 99%**, lixas d'água grão `320/400` e `600`, tubos termo-retráteis variados (incluindo `Ø 12–25 mm` transparente para o bastão TX).

### 0.3 Ferramentas de Bancada
- Multímetro digital, ferro de solda ponta fina (`30–60 W`), pinça longa curva, régua metálica milimetrada / paquímetro, estilete afiado (para corte por vinco repetido em policarbonato/acrílico `2 mm`), micro-retífica ou furadeira manual com brocas **`1,5 mm` (piloto)**, **`1,8 mm` (mancais da biruta)**, **`2,5 mm`**, **`3,2 mm`** e **`3,5 mm`**, lima agulha chata (para acertar os cantos vivos do rasgo `19,2 × 13,0 mm`) e uma vareta de bambu/churrasco de `25 cm`.

---

## Etapa 1 — Bancada Fora do Casco: Software (`v16.0` / `v4.0`), Bastão TX e Antena RF

### 1.1 Fundamento Técnico
Em `433,4 MHz` (modo `FU3 @ 9600 bps`), o módulo `HC-12` drena `~16 mA` em escuta, mas salta abruptamente para **`~100 mA`** durante os pulsos de transmissão (`+20 dBm`). Em cabos USB OTG finos alimentados pela bateria do celular, a indutância e resistência de contato de jumpers Dupont soltos geram quedas transitórias de tensão ($\Delta V = R \cdot \Delta I$) que travam o conversor USB-Serial ou corrompem bytes. O capacitor local de `100–470 µF` fornece essa energia instantânea em `< 10 µs`, enquanto o radial de `164,0 mm` no topo do mastro fornece o plano de terra ($\lambda/4 \times 0,95$, onde $\lambda = 692\text{ mm}$) que faltava à mola helicoidal, somando **`+3,0 dB`** limpos ao orçamento de link e eliminando retorno de RF pela malha do coaxial até o Arduino.

![Prancha 02/08 — Bastão Transmissor USB OTG Blindado e Dipolo 433 MHz](images/cad_02_bastao_tx_e_radial_rf.svg)

| Estado Auditado Antes (Com Jumpers e Mola Exposta) | Referência Fotográfica do Bastão TX |
| :---: | :---: |
| ![Foto real do módulo HC-12 no bastão TX](images/audit_tx_top.jpg) | ![Foto real dos jumpers USB expostos no bastão TX](images/audit_tx_usb.jpg) |

### 1.2 Passo a Passo de Bancada

- **Passo 1.1 — Gravar o Firmware v16.0 no Arduino Nano:**
  1. Conecte o Arduino Nano do veleiro ao computador via cabo Mini-USB/USB-C (**com a chave geral da bateria do barco DESLIGADA**, alimentando apenas o Nano pelo USB).
  2. Abra [Veleiro.ino](file:///C:/Users/souza/Veleiro/ArduinoEmbarcado/Veleiro/Veleiro.ino) na Arduino IDE.
  3. Selecione **Tools → Board → Arduino Nano** e **Processor → ATmega328P (Old Bootloader)** *(ou `ATmega328P` padrão, conforme o bootloader do seu clone)* e clique em **Upload**.
  4. Aguarde `Done uploading` (~71% de Flash utilizada). *Graças ao sistema Plug-and-Play com timeout I2C, o Nano já roda 100% estável mesmo sem nenhum sensor soldado ainda.*
- **Passo 1.2 — Instalar o Aplicativo Android v4.0:**
  1. Copie [ControleVeleiroV4.apk](file:///C:/Users/souza/Veleiro/ControleCelular/ControleVeleiroV4.apk) para o smartphone Android e instale (autorizando atualização sobre a v3.0 se solicitado).
  2. Abra o App em modo paisagem e confirme o novo painel **Cockpit Naval** com as três pílulas superiores `IMU`, `MAG` e `VENTO` (inicialmente cinzas).
- **Passo 1.3 — Reforma Definitiva do Bastão Transmissor USB OTG:**
  1. Remova a fita crepe/isolante antiga e desconecte/descarte os jumpers Dupont entre o conversor USB-Serial (`CH340`/`CP2102`) e o `HC-12`.
  2. Corte **4 fios flexíveis curtos (`15 a 25 mm`)** e solde diretamente nos furos/pads das duas placas seguindo o cruzamento UART obrigatório:
     - `5V` (Conversor USB) $\longrightarrow$ **`VCC`** (`HC-12`)
     - `GND` (Conversor USB) $\longrightarrow$ **`GND`** (`HC-12`)
     - `TXD` (Conversor USB) $\longrightarrow$ **`RXD`** (`HC-12`)
     - `RXD` (Conversor USB) $\longrightarrow$ **`TXD`** (`HC-12`)
     - Pino **`SET`** do `HC-12`: **deixar totalmente aberto/sem solda** (se aterrado, o rádio entra em modo de comandos `AT` e para de transmitir!).
  3. Solde o **capacitor eletrolítico `100 µF a 470 µF (≥ 10 V)`** diretamente nos pinos do `HC-12`: terminal da **faixa branca/cinza (`-`) no `GND`** e terminal longo **`(+)` no `VCC`**, dobrando o corpo do capacitor deitado sobre a placa para ficar compacto.
  4. Alinhe delicadamente a **mola helicoidal de `433 MHz`** para ficar reta no prolongamento da placa, tomando cuidado para não encostar espira com espira, e vista-a com um pedaço de **termo-retrátil transparente** (ou tubinho plástico rígido de caneta, **jamais metálico** e mantendo `≥ 20 mm` longe de moedas/chaves).
  5. Aplique uma gota de cola quente neutra ou silicone entre a traseira do conversor USB e o `HC-12` para aliviar esforço mecânico nos fios e feche todo o bastão com um **tubo termo-retrátil largo (`Ø 20–25 mm`)**.
- **Passo 1.4 — Upgrade Opcional do Radial $\lambda/4$ no Topo do Mastro (`+3 dB`):**
  1. No topo do mastro (`Cota Y = 550 mm`, onde a malha externa trançada do cabo coaxial `RG174` termina antes da mola helicoidal), estanhe a pontinha de um fio fino isolado/esmaltado de **`164,0 mm ± 2,0 mm`** (raspe `3 mm` do esmalte na ponta a soldar).
  2. Solde essa ponta **exclusivamente na malha externa (GND)** do coaxial — **nunca no pino vivo central da mola**!
  3. Estique os `164,0 mm` do fio **para baixo**, descendo paralelo e colado ao mastro de fibra de vidro com 3 anéis finos de termo-retrátil ou fita isolante líquida, deixando a ponta inferior do fio isolada (aberta no ar, sem ligar em nada embaixo).

### 1.3 ✅ Portão de Verificação da Etapa 1
- [ ] Multímetro em continuidade no bastão TX: **não há curto** entre `VCC` e `GND` (o bip pode dar um pulso de `0,1 s` ao carregar o capacitor e parar em resistência alta `> 10 kΩ`).
- [ ] No topo do mastro: multímetro confirma **circuito aberto (`OL`)** entre a mola helicoidal e o novo fio radial de `164 mm`, e **continuidade (`< 1 Ω`)** entre o fio radial e o `GND` do Arduino.
- [ ] Plugando o bastão TX no celular via OTG e ligando o barco: o App v4.0 muda para **`RF OK`** (verde) em até `2 segundos` e exibe a tensão da bateria no topo.

---

## Etapa 2 — Reforma da Chave Geral (`0 µA`) e Instalação Interna do Barramento I2C

> [!TIP]
> **Aproveite as duas aberturas do convés!** Com os furos de bombordo (`27 × 25 mm`) e estibordo (`58 × 28 mm`) abertos ao mesmo tempo (veja foto abaixo), coloque uma lanterna iluminando por bombordo enquanto trabalha com pinça/vareta por estibordo — você terá visão clara até o bico interno da proa!

![Vista real dos dois furos dianteiros abertos antes do fechamento](images/audit_front_deck.jpg)

### 2.1 Fundamento Técnico: Por que o Corte Pós-Chave e o Pino `3V3` no `AS5600` são Vitais?

1. **Eliminação do Dreno Parasita na LiPo Fixa:** Com a bateria `LiPo 2S` (`8,4 V` cheia) alojada permanentemente no casco, se o divisor resistivo `R1 = 100 kΩ` + `R2 = 10 kΩ` permanecer conectado direto ao `+Bateria` antes da chave, circula continuamente:
   $$I_{\text{parasita}} = \frac{8,0\text{ V}}{110\text{ k}\Omega} \approx 72,7\text{ }\mu\text{A} \implies \sim 53\text{ mAh/mês}$$
   Se o barco ficar guardado na prateleira com a bateria meia-carga após velejar, em poucos meses a tensão cai abaixo de `2,5 V/célula`, inchando e inutilizando a LiPo. Movendo a entrada de `R1 (100 kΩ)` para o nó **pós-chave**, o consumo desligado cai para **`0,00 µA` reais**.
2. **Proteção de `3,3 V` do Chip `AS5600` (Placa Branca):**
   - Os módulos `GY-521 (MPU6050)` e `GY-271 (QMC5883L)` trazem na placa um micro-regulador linear de 5 pinos (`SOT-23-5`, `3,3 V`) e resistores pull-up de `4,7 kΩ` ligados ao `3,3 V` interno: por isso o pino `VCC` deles aceita **`5,0 V`** do `Buck 2` com perfeição.
   - Já o módulo branco comum do **`AS5600` NÃO possui regulador de tensão**: de fábrica, ele vem com o resistor SMD **`R1 = 0 Ω`** interligando `VCC` direto ao pino `VDD3V3` do chip (cuja tensão máxima absoluta de ruptura é **`3,6 V`**!). Alimentar `VCC` dessa placa em `5,0 V` queima o sensor instantaneamente.
   - **Solução Limpa:** Alimentar o `VCC` do `AS5600` diretamente no pino **`3V3` do Arduino Nano** (saída regulada de `3,30 V` capaz de fornecer até `50 mA`, enquanto o `AS5600` consome apenas `1,5 mA`). Os resistores pull-up de `4,7 kΩ` para `3,3 V` das placas `GY-521`/`GY-271` grampeiam o barramento I2C (`A4`/`A5`) em **`~3,40 V`** (abaixo do limite de `3,6 V` dos 3 chips), enquanto o pull-up fraco interno (`~37 kΩ`) e o timeout de hardware de `3 ms` do Firmware `v16.1` garantem que o Arduino inicialize instantaneamente mesmo na Etapa 1 sem nenhum sensor soldado!

![Prancha 03/08 — Esquema Elétrico de Corte Total e Barramento I2C Misto](images/cad_03_esquema_eletrico_chave_i2c.svg)

### 2.2 Passo a Passo — Fiação da Chave Geral e Divisor (`A0`)

- **Passo 2.1 — Isolar a Bateria antes de Soldar:**
  1. Desligue a chave atual e proteja qualquer ponta viva da LiPo 2S com fita isolante durante o manuseio (nunca corte os fios vermelho e preto da LiPo juntos com o mesmo alicate!).
- **Passo 2.2 — Reorganizar o Nó da Chave `KCD11` (Bombordo):**
  1. Solde o fio positivo **`+BAT` vindo direto da LiPo 2S** **sozinho** no terminal de entrada da chave `KCD11` (deixe ~`10 cm` de folga de fio para você conseguir puxar a chave para fora do furo `27 × 25 mm` na Etapa 3!).
  2. No terminal de saída da chave (`+V_SW`), unifique os **três** positivos de consumo do barco:
     - Entrada `IN+` do **Buck 1 (`6,0 V` — Servos)**;
     - Entrada `IN+` do **Buck 2 (`5,0 V` — Arduino Nano pino `5V`, `HC-12`, LEDs)**;
     - Terminal superior do resistor **`R1 = 100 kΩ`** do sensor de bateria.
  3. Confirme que a junção entre `R1 (100 kΩ)` e `R2 (10 kΩ)` vai ao pino **`A0`** do Arduino Nano, e solde em paralelo com `R2` (entre `A0` e `GND`) o **capacitor cerâmico de `100 nF` (`104`)** para filtrar ruídos de chaveamento dos Bucks e picos do servo `MG996R`.
  4. Garanta que o cabo de balanceamento **`JST-XH` (3 vias)** da LiPo 2S está livre, íntegro e alcança facilmente a abertura de estibordo (`58 × 28 mm`) para recarga futura.

### 2.3 Passo a Passo — Construção do Chicote I2C em "Y" Fora do Barco

Monte e solde o chicote dos 3 sensores **em cima da mesa** antes de inseri-los no casco (muito mais fácil e limpo!):

| Pino no Sensor | **`MPU6050` (`GY-521`)**<br>*(Cabo ~`8 cm`)* | **`QMC5883L` (`GY-271`)**<br>*(Cabo ~`10 cm`)* | **`AS5600` (Placa Branca)**<br>*(Cabo ~`16 cm` até a proa)* | Destino no **Arduino Nano** |
| :--- | :---: | :---: | :---: | :--- |
| **`VCC`** | Fio Vermelho (`+5,0 V`) | Fio Vermelho (`+5,0 V`) | ⚠️ **Fio Laranja/Amarelo (`+3,3 V`!)** | `MPU` e `MAG` → **`5V`** (Buck 2)<br>`AS5600` → Pino **`3V3`** do Nano! |
| **`GND`** | Fio Preto | Fio Preto | Fio Preto (**+ ponte p/ pino `DIR`!**) | **`GND`** comum |
| **`SDA`** | Fio Verde | Fio Verde | Fio Verde | Pino **`A4`** |
| **`SCL`** | Fio Roxo / Azul | Fio Roxo / Azul | Fio Roxo / Azul | Pino **`A5`** |
| **Demais pinos** | `AD0, INT, XDA, XCL`: abertos | `DRDY`: aberto | **`DIR`: soldar junto ao `GND` na placa!**<br>`OUT` e `GPO`: abertos | — |

- **Passo 2.3 — Ponte `DIR → GND` na Placa `AS5600`:**
  1. Na própria plaquinha branca do `AS5600`, faça uma pequena ponte de solda (ou fiozinho curto) ligando o pad **`DIR`** ao pad **`GND`** vizinho. Isso fixa o sentido elétrico de contagem angular (evitando pino flutuante com alta impedância).
  2. Solde as pontas dos 4 fios finos (`AWG 28–30`, `~16 cm`) diretamente nos furos `VCC`, `GND`, `SDA` e `SCL` da placa `AS5600` (sem barra de pinos alta, para a placa ficar bem rasinha sob o convés da proa!).
  3. Faça o mesmo (sem barra de pinos alta!) no `QMC5883L` (`~10 cm` de cabo) e no `MPU6050` (`~8 cm` de cabo).
- **Passo 2.4 — União em "Y" e Ligação no Arduino Nano:**
  1. Una e solde os 3 fios Verdes (`SDA`) em um único fio curto ligado ao pino **`A4`** do Nano; isole a emenda com termo-retrátil fino (`Ø 2 mm`).
  2. Una e solde os 3 fios Roxos/Azuis (`SCL`) em um único fio curto ligado ao pino **`A5`** do Nano; isole com termo-retrátil.
  3. Una os 3 fios Pretos (`GND`) ao barramento **`GND`** do Nano.
  4. Una **apenas** os 2 fios Vermelhos (`MPU6050` + `QMC5883L`) ao rail **`+5,0 V`** (`Buck 2` / pino `5V`).
  5. Solde o fio Laranja/Amarelo do **`AS5600` sozinho** diretamente no pino **`3V3`** do Arduino Nano.

### 2.4 Passo a Passo — Teste a Quente e Colagem Interna na Posição Paramétrica

- **Passo 2.5 — Teste Elétrico e Diagnóstico dos 3 Sensores Antes de Colar:**
  1. **Antes de ligar a chave**, meça com o multímetro na escala de tensão DC ou continuidade: confirme que não há curto entre `5V` e `GND`, nem entre `3V3` e `5V`!
  2. Ligue a chave geral, conecte o bastão TX ao celular e abra o App v4.0:
     - Na barra superior, **`IMU`** e **`MAG`** devem ficar **VERDES** imediatamente!
     - **`VENTO`** ficará **VERMELHO** (se sem ímã perto) ou **VERDE/ÂMBAR** quando você encostar o ímã diametral `Ø 6 × 2 mm` a `~2–3 mm` da face do chip preto de 8 perninhas do `AS5600`!
  3. Abra **`🧭 CALIBRAR`**: gire o ímã diametral *deitado* paralelo sobre o chip `AS5600` e veja `AWA` variar suavemente de `-180°` a `+180°` com status **`Ímã: IDEAL OK`**. *(Se `AWA` ficar travado mesmo com `IDEAL OK`, o ímã está em pé ou é axial — veja a Prancha 07 na Etapa 6!).*
- **Passo 2.6 — Técnica da Vareta Guia para Colar o `AS5600` sob a Proa (`X = 25,0 mm`):**
  1. Meça por fora do convés **`25,0 mm` a partir do bico da proa** na linha de centro (`17 mm` à frente do gancho do estai de proa) e faça um pontinho suave a lápis.
  2. Prenda provisoriamente a parte de trás da placa `AS5600` na ponta de uma **vareta de bambu de `25 cm`** usando um rolinho fraco de fita crepe invertida, deixando **o chip preto SOIC-8 de 8 pinos voltado para CIMA** (ele vai encostar na face interna da madeira balsa do teto!).
  3. Com o App v4.0 ligado em `🧭 CALIBRAR`, leve o `AS5600` com a vareta pela escotilha de estibordo até encostar por baixo do pontinho `X = 25,0 mm`, e coloque o **ímã diametral solto por cima do convés** naquele ponto:
     - O ímã vai até "sentir" levemente e o App mostrará **`AS5600: OK | Ímã: IDEAL OK`** através da madeira balsa intacta!
     - Deslize milimetricamente o ímã por cima até achar o centro exato de leitura mais estável e **marque esse centro exato no convés com caneta permanente fina** (ali ficará centralizado o vão livre do pórtico da biruta na Etapa 6!).
  4. Retire a vareta, aplique duas gotas generosas de **silicone neutro espesso** (ou massa epóxi/cola quente de alta aderência) nas **bordas laterais** da plaquinha branca `AS5600` (deixando o topo do chip preto limpo para encostar rente na madeira sem aumentar a distância!) e pressione-a contra o teto interno em `X = 25,0 mm` por 2 minutos até firmar, puxando a vareta com cuidado para soltar a fita crepe.
- **Passo 2.7 — Fixação do `QMC5883L` (`X = 132 mm`) e do `MPU6050` (`X = 156 mm`):**
  1. Cole o **`QMC5883L`** nivelado no fundo/berço central em **`X ≈ 130 a 135 mm`** (entre as duas aberturas dianteiras, bem longe do servo `MG996R` que está atrás do mastro em `X = 214 mm` e a `> 100 mm` do `AS5600`), usando fita dupla-face espuma acrílica (VHB) + gota de silicone neutro (**jamais use parafusos de aço perto da bússola!**).
  2. Cole o **`MPU6050`** firme e plano no fundo central em **`X ≈ 155 mm`** (logo à frente do pé do mastro) com fita VHB + silicone neutro. Prenda os fiozinhos finos do chicote I2C na lateral interna com gotinhas de silicone para não enroscarem no cabo `JST-XH` da bateria.

### 2.5 ✅ Portão de Verificação da Etapa 2
- [ ] **Chave OFF:** Multímetro nos pinos de saída dos dois Bucks marca **`0,00 V`** e o pino `A0` marca **`0,00 V`**.
- [ ] **Chave ON:** `Buck 1 = 6,00 V ± 0,15 V`; `Buck 2 = 5,00 V ± 0,10 V`; Pino **`3V3` do Nano = `3,30 V ± 0,10 V`** (medido direto no pad `VCC` do `AS5600`!).
- [ ] **App v4.0:** `IMU: OK`, `MAG: OK`, `AS5600: OK` (e `Ímã: IDEAL OK` ao pousar o ímã sobre a marcação externa em `X = 25 mm`). **Retire e guarde o ímã longe do barco** antes de ir para as Etapas 3, 4 e 5!

---

## Etapa 3 — Fechamento Estanque Definitivo do Furo de Bombordo (`KCD11` IP67)

### 3.1 Fundamento Técnico
A borda externa do furo de bombordo (`27,0 × 25,0 mm`) mergulha na água aos **`24,4°` de adernamento**. Como nenhum componente interno precisa ser retirado por esse furo menor (toda manutenção/recarga ocorre pela escotilha maior de estibordo), a solução mais leve e confiável é **selá-lo estruturalmente em caráter permanente** com uma sub-placa rígida de `34,0 × 32,0 mm` (garantindo `3,5 mm` de pista contínua de colagem epóxi nos 4 lados) e acionar a energia externamente através do **capuz de silicone moldado IP67**.

![Prancha 04/08 — Sub-Placa de Bombordo e Vedação IP67 da Chave KCD11](images/cad_04_subplaca_bombordo_kcd11.svg)

### 3.2 Tabela Paramétrica de Fabricação (Bombordo)
| Cota | Valor Nominal | Tolerância | Observação de Bancada |
| :--- | :---: | :---: | :--- |
| **Dimensão Externa da Sub-Placa** | `34,0 × 32,0 mm` | `± 0,5 mm` | Arredondar os 4 cantos externos com lixa (`R ≈ 2 mm`) |
| **Espessura da Chapa** | `2,0 mm` | `1,5 a 2,5 mm` | Acima de `2,8 mm` as garras elásticas da `KCD11` não travam; `2,0 mm` é ideal |
| **Rasgo Retangular Central (`KCD11`)** | `19,2 × 13,0 mm` | `+0,2 / -0,1 mm` | Fazer menor (`18,5 × 12,5 mm`) e abrir na lima chata testando a chave! |
| **Largura da Aba de Colagem no Convés** | `3,5 mm` (perimetral) | `≥ 3,0 mm` | Sobrepõe o furo original de `27,0 × 25,0 mm` |

### 3.3 Passo a Passo de Bancada

- **Passo 3.1 — Recortar a Sub-Placa e Abrir o Rasgo `19,2 × 13,0 mm` Sem Trincar:**
  1. Risque com caneta fina/ponta seca o retângulo externo de `34,0 × 32,0 mm` e o retângulo central de `19,2 × 13,0 mm` numa placa de PVC rígido ou Policarbonato `2,0 mm`.
  2. **Técnica anti-trinca para o rasgo interno:** Apoiado sobre um toquinho plano de madeira de sacrifício, faça 4 furos de `Ø 3,0 mm` tangenciando os **cantos internos** do retângulo `19,2 × 13,0 mm`, mais uma fileira de furinhos próximos. Una os furos com estilete forte ou micro-disco/serrinha e dê o acabamento reto com **lima agulha chata** até a chave `KCD11` entrar justa com um *"clique"* firme das garras laterais.
  3. Recorte o contorno externo `34,0 × 32,0 mm` (passando o estilete 6 a 8 vezes contra régua metálica e dobrando na quina da mesa, ou serrinha fina) e lixe as bordas.
- **Passo 3.2 — Montagem do Capuz IP67 e Colagem Estrutural no Convés:**
  1. Puxe os dois fios já soldados da chave `KCD11` para fora pelo furo `27 × 25 mm` do convés, passe-os por baixo através do rasgo `19,2 × 13,0 mm` da sub-placa (antes de encaixar ou soldando com a sub-placa já enfiada no fio!).
  2. Aplique um **filete finíssimo contínuo de silicone neutro** ao redor do rasgo na face superior da sub-placa, encaixe a `KCD11` até travar e rosqueie/vista o **capuz de silicone estanque IP67**, garantindo que o lábio de borracha do capuz fique 100% assentado contra a sub-placa.
  3. No convés do barco, **lixe com grão 320/400** uma faixa de `5 mm` ao redor do furo `27 × 25 mm` (tirando o brilho liso da tinta para o epóxi ancorar quimicamente) e lixe também a borda inferior de `3,5 mm` da sub-placa. Limpe ambos com **álcool isopropílico**.
  4. Misture **resina epóxi bicomponente**, aplique um cordão contínuo sem falhas na faixa de `3,5 mm` ao redor do furo e assente a sub-placa pressionando levemente até estufar um micro-filete uniforme de epóxi em todo o contorno externo (`360°`). Prenda com fita crepe leve sem escorregar e aguarde a cura completa.

### 3.4 ✅ Portão de Verificação da Etapa 3
- [ ] Inspeção visual com lupa/lanterna nos 4 lados da sub-placa: **zero poros ou frestas** no filete perimetral de epóxi.
- [ ] Acionamento externo macio do botão `I / O` através do capuz flexível de silicone, ligando e desligando todo o barco.

---

## Etapa 4 — Injeção Retrógrada de Graxa no Tubo do Leme e Anel Raspador

### 4.1 Fundamento Técnico: Hidrostática Capilar vs. Fusão Solar
Com os dois compartimentos de popa já selados, o único caminho entre a água do lago e o interior do casco na popa é a folga anular ($\delta_r \approx 0,25\text{ mm}$) entre o eixo do leme (`Ø ~2,0 mm`) e o tubo da madre (`L ≈ 30 mm`).
- **Por que a vaselina farmacêutica falha catastroficamente:** A vaselina funde a **`37 °C–48 °C`**. Sob sol de verão, o convés vermelho escuro atinge **`50 °C–55 °C`**: a vaselina vira óleo líquido de baixa viscosidade, escorre pela gravidade para a água e deixa o tubo aberto no momento em que o casco esfria na água e puxa vácuo interno (`-10,2 kPa` antes da membrana `ePTFE` da Etapa 5!).
- **Por que a Graxa de Silicone Dielétrica `NLGI #2` (ou Náutica `PTFE`) é definitiva:** Possui tensão de escoamento plástica (*yield stress* $\tau_y \approx 400\text{ Pa}$) e ponto de gota **`> 190 °C–200 °C`**. Em um anel de `L = 30 mm` e folga `h = 0,25 mm`, a pressão diferencial necessária para deslocar o tampão de graxa é:
  $$\Delta P_{\text{ruptura}} \approx \frac{2 \cdot \tau_y \cdot L}{h} = \frac{2 \times 400 \times 0,030}{0,00025} = \mathbf{96.000\text{ Pa}\ (\approx 9,8\text{ m de coluna d'água!})}$$
  Como a submersão real da popa do veleiro gera apenas **`~343 Pa` (`3,5 cm H₂O`)**, o fator de segurança hidrostático passa de **250×**, mantendo torque de atrito desprezível para o servo!

![Prancha 05/08 — Injeção Retrógrada de Graxa no Tubo do Leme e Anel Raspador](images/cad_05_injecao_retrograda_leme.svg)

| Detalhe Real da Saída Inferior do Tubo da Madre do Leme na Popa |
| :---: |
| ![Foto real do eixo e saída do tubo do leme na popa](images/audit_stern_rudder.jpg) |

### 4.2 Passo a Passo de Bancada

- **Passo 4.1 — Preparar a Cânula Flexível e a Seringa Sem Bolhas:**
  1. Pegue um cateter intravenoso **`20G` ou `22G`**, puxe e **descarte imediatamente a agulha metálica interna**, ficando apenas com o **tubinho plástico flexível translúcido** com cone Luer (ele nunca risca o epóxi/madeira e curva suavemente junto ao eixo!). *(Alternativa caseira: aqueça levemente o bico plástico de uma seringa ou tubinho de spray WD-40/cotonete e estique até afinar para `Ø ext ~0,9 mm`, cortando reto).*
  2. Preencha uma seringa de `1 mL` ou `3 mL` pela culatra (retirando o êmbolo por trás e colocando a **Graxa de Silicone `NLGI #2`** com espátula limpa), recoloque o êmbolo, encaixe a cânula plástica e empurre até sair um fio contínuo de graxa sem "estalidos" de bolhas de ar.
- **Passo 4.2 — Posicionamento Invertido (`180°`) com Furo de Estibordo ABERTO:**
  1. Confirme que a janela dianteira de estibordo (`58 × 28 mm`) está **totalmente aberta** (respiro livre $\Delta P = 0$).
  2. Apoie o barco **de cabeça para baixo** sobre dois blocos macios de espuma/toalha dobrada na bancada (protegendo a base do mastro/convés — lembre-se que a biruta externa ainda não foi colada!).
  3. Se havia resquício de óleo ou vaselina antiga na saída do leme, limpe com papel absorvente e cotonete levemente umedecido em álcool isopropílico.
- **Passo 4.3 — Injeção Retrógrada com Giro Simultâneo do Leme:**
  1. Ligue a chave de bombordo e conecte o App v4.0 no celular.
  2. Deslize a cânula plástica flexível **`15 a 20 mm` para dentro** da fresta entre o eixo do leme e o tubinho da madre.
  3. Comece a injetar **muito devagar (`0,3 a 0,6 mL` no total)** enquanto, com a outra mão no celular, **arrasta o slider do Leme suavemente de `Bombordo (-128)` a `Estibordo (+127)`** repetidas vezes e vai **recuando a cânula lentamente (`~2 mm` por segundo)** até a boca externa.
  4. Quando um anel contínuo e uniforme de graxa limpa aflorar em `360°` na boca inferior do tubo sem bolhas, pare de injetar.
- **Passo 4.4 — Instalação do Micro Anel Raspador Externo:**
  1. Corte uma fatia reta de **`2,0 mm` de largura** de um tubinho de silicone de modelismo com **`DI ~1,5 mm`** (para entrar justo abraçando o eixo de `~2,0 mm`; se a pá do leme for fixa e não sair por baixo, faça um corte oblíquo de `45°` num micro O-ring, vista no eixo e feche a emenda com `0,1 gota` de cianoacrilato *apenas na borracha* longe do eixo, ou passe pela ponta livre se desmontável).
  2. Empurre o anelzinho pelo eixo até encostar suavemente na boca inferior do tubo sobre um filme fino de graxa (não aperte a ponto de frear o servo: o servo deve centrar livremente sem zumbido!).

### 4.3 ✅ Portão de Verificação da Etapa 4
- [ ] No App v4.0, com `Auto-Centro` ligado: dê comandos rápidos de leme total à esquerda e à direita e solte — o leme retorna ao centro exato (`0`) com velocidade normal e **o micro servo fica silencioso (sem ficar forçando/zumbindo parado)**.
- [ ] Visualmente na saída inferior da popa: anel contínuo de graxa + retentor de silicone sem frestas.

---

## Etapa 5 — Escotilha Dianteira IP68 100% Externa em Estibordo (`Aba-Gaveta + ePTFE`)

### 5.1 Fundamento Técnico: Por que Aba-Gaveta em `"L"` + `2× M2.5` + Membrana `ePTFE`?
Esta escotilha resolve **três desafios físicos simultâneos** documentados na auditoria:
1. **Imersão Dinâmica aos `24,0°`:** A borda direita do furo `58 × 28 mm` está a apenas **`~6 mm`** da quina do costado. Em qualquer perna de orça com vento de `9+ nós`, essa borda mergulha sob água corrente. A **Aba-Gaveta em `"L"` contínua de `70,0 mm`** cria um engaste mecânico ininterrupto justamente nessa borda crítica (onde cabem apenas `5,0 mm` de largura e não caberiam parafusos!), funcionando como dobradiça rígida de compressão uniforme.
2. **Termodinâmica do Casco Fechado ($\pm 10,2\text{ kPa}$):** Pela Lei dos Gases Ideais ($P_2 = P_1 \cdot T_2/T_1$), aquecer o ar interno de `25 °C` (`298 K`) para `55 °C` (`328 K`) eleva a pressão interna em **`+10,2 kPa` (`+104 cm H₂O`)**, empurrando a tampa `58 × 28 mm` para cima com **`~1,69 kgf`** (capaz de descolar tampas magnéticas!) e criando vácuo de `-10,2 kPa` ao entrar na água fria. A **membrana microporosa hidrofóbica `ePTFE`** possui poros de `~0,2 µm`: moléculas de ar passam livremente (mantendo $\Delta P \approx 0\text{ Pa}$ sempre!), enquanto a gota de água (tensão superficial alta) é bloqueada até pressões de metros de profundidade (`IP68`).
3. **Montagem `100%` por Cima:** Os **2 prisioneiros inox `M2.5` invertidos** são travados na moldura *na mesa, antes de colar no barco* — zero necessidade de segurar porca por dentro do casco!

![Prancha 06/08 — Escotilha IP68 100% Externa de Estibordo (3 Vistas)](images/cad_06_escotilha_ip68_estibordo.svg)

### 5.2 Tabela Paramétrica de Corte e Furação (4 Peças Planas em Policarbonato `2,0 mm`)
| Peça | Dimensões Externas | Recortes / Furações Exatas | Quantidade |
| :--- | :---: | :--- | :---: |
| **A. Moldura Base ("Colarinho")** | **`70,0 × 42,0 mm`**<br>*(esp. `2,0 a 3,0 mm`)* | • Janela retangular interna **`58,0 × 28,0 mm`** deslocada assimetricamente:<br>  – Aba Estibordo = **`5,0 mm`** \| Aba Interna (Mastro) = **`9,0 mm`** (`5+28+9 = 42,0 mm`)<br>  – Aba Proa = **`6,0 mm`** \| Aba Popa = **`6,0 mm`** (`6+58+6 = 70,0 mm`)<br>• **`2×` Furos `Ø 2,5 mm`** na aba de `9,0 mm` (centrados a `4,5 mm` da borda interna, a `17,0 mm` das pontas = **`36,0 mm` entre centros**), **escareados na face INFERIOR** | `1×` |
| **B. Tira Espaçadora do `"L"`** | **`70,0 × 2,0 mm`** | Espessura/altura = **`3,0 mm`** (se usar chapa de `2,0 mm`, cole uma tirinha fina extra de `1,0 mm` para dar `~2,8–3,0 mm` de altura livre para tampa `2 mm` + gaxeta `1 mm`!) | `1×` |
| **C. Aba Retentora Superior do `"L"`** | **`70,0 × 5,0 mm`** | Espessura = **`2,0 mm`** (forma o teto da fenda horizontal de `3,0 mm` prof. × `3,0 mm` alt.) | `1×` |
| **D. Tampa Transparente** | **`66,0 × 39,0 mm`**<br>*(Policarbonato `2,0 mm`)* | • **`2×` Furos folgados `Ø 3,2 mm`** espaçados **`36,0 mm`** entre centros (a `5,5 mm` da borda interna e `15,0 mm` das pontas: `15+36+15 = 66,0 mm`)<br>• **`1×` Furo central `Ø 3,5 mm`** para o disco adesivo `ePTFE` (`Ø 10–12 mm` por baixo) | `1×` |

> [!WARNING]
> **Regra Anti-Embaçamento da Tampa Transparente:** **NUNCA use Super Bonder (cianoacrilato) na Tampa Transparente (`Peça D`) nem feche a tampa enquanto houver cianoacrilato fresco por perto!** Os vapores de cianoacrilato polimerizam na superfície do acrílico/policarbonato transparente deixando uma mancha branca leitosa permanente. Na tampa transparente, use apenas o adesivo próprio do disco `ePTFE` (ou um micro-filete periférico de silicone neutro).

### 5.3 Passo a Passo de Fabricação na Bancada (Fora do Barco)

- **Passo 5.1 — Cortar e Furar a Moldura Base (`Peça A`) e Cravar os 2 Prisioneiros `M2.5`:**
  1. Risque na placa de `2,0–3,0 mm` o retângulo `70,0 × 42,0 mm` e a janela interna assimétrica `58,0 × 28,0 mm` (`9,0 mm` de um lado, `5,0 mm` do outro, `6,0 mm` nas pontas).
  2. Antes de destacar a peça, apoie sobre madeira plana e fure os **2 furos dos prisioneiros na aba larga de `9,0 mm`**: comece com **broca piloto `1,5 mm`** em baixa rotação, passe para **`2,5 mm`** e faça um **escareado cônico na face INFERIOR** (usando a ponta de uma broca de `5,0 mm` girada **com a mão**, sem furadeira!) apenas o suficiente para a cabeça chata do parafuso `M2.5 × 10 mm` ficar **100% rente ou `0,1 mm` enterrada** na face de baixo.
  3. Abra a janela central `58,0 × 28,0 mm` (4 furos nos cantos + corte reto guiado por régua metálica + lima plana) e recorte o perímetro externo `70,0 × 42,0 mm`.
  4. Insira os **`2` parafusos inox `M2.5 × 10 mm` cabeça chata de baixo para cima** e trave as cabeças no escareado com **epóxi bicomponente** (garantindo que os pinos fiquem perpendiculares a `90°` e que a face inferior da moldura continue totalmente plana sobre a mesa!).
- **Passo 5.2 — Colar a Aba-Gaveta em `"L"` (`Peças B + C`) na Borda Estreita (`5,0 mm`):**
  1. Lixe levemente com grão `400` as superfícies de contato das tiras `B` (`70 × 2 mm`, altura `3 mm`) e `C` (`70 × 5 mm`).
  2. Cole a **Tira Espaçadora `B`** rente à borda mais externa da aba estreita de `5,0 mm` com epóxi estrutural.
  3. Cole por cima dela a **Aba Superior `C` (`70 × 5 mm`)**, alinhada por fora: olhando de perfil, você terá uma canaleta/gaveta horizontal limpa de **`3,0 mm` de profundidade × `3,0 mm` de altura** virada para o centro da janela!
- **Passo 5.3 — Preparar a Tampa Transparente (`Peça D`) com Membrana `ePTFE`:**
  1. Recorte o retângulo transparente `66,0 × 39,0 mm`, mantendo o plástico protetor original até terminar de furar.
  2. Confira o encaixe a seco: incline a tampa `~15°`, encaixe a borda longa dentro da gaveta em `"L"` e marque exatamente onde a ponta dos 2 parafusos `M2.5` toca a tampa; fure ali com piloto `1,5 mm` → **`Ø 3,2 mm`** (essa folga de `0,7 mm` em relação ao parafuso `2,5 mm` é o que permite a tampa descer em arco dentro da gaveta `"L"` sem enroscar na rosca!).
  3. No centro livre da tampa, faça `1` furo limpo de **`Ø 3,5 mm`**, remova rebarbas, limpe a **face INFERIOR** com álcool isopropílico e cole centralizado por baixo o **disco adesivo hidrofóbico `ePTFE` (`Ø 10–12 mm`)**, pressionando apenas as bordas adesivas do disco (sem furar o centro branco microporoso!).
- **Passo 5.4 — Moldar a Gaxeta Plana de Silicone com Filme PVC (Segredo de Vedação IP68):**
  1. Com a moldura base limpa sobre a bancada, aplique um **cordão contínuo e sem interrupções (`Ø ~2,0 mm`) de silicone de cura neutra** em toda a volta da janela `58 × 28 mm` — passando *por dentro* dos 2 prisioneiros `M2.5` e entrando junto à entrada da gaveta em `"L"`.
  2. Cubra toda a moldura com um pedaço esticado de **filme plástico PVC de cozinha** (fazendo dois furinhos mínimos no filme apenas para os 2 pinos `M2.5` atravessarem).
  3. Encaixe a tampa transparente por cima do filme PVC e rosqueie levemente as porcas `M2.5` **apenas até achatar o topo do cordão em uma pista plana uniforme de `~1,5 a 1,8 mm` de espessura** (não esmague até zero!).
  4. Deixe curar intocado por **24 horas**. Destarraxe, retire a tampa e descole delicadamente o filme PVC: a gaxeta elástica ficará **vulcanizada na moldura base** e **100% anti-aderente na tampa**, casando com precisão micrométrica!

### 5.4 Passo a Passo de Colagem por Cima do Convés
- **Passo 5.5 — Organização Interna Final e Colagem Única:**
  1. Pela janela de estibordo, cole um pedacinho pequeno de velcro adesivo na parede interna alta para deixar o conector **`JST-XH` de balanceamento da LiPo 2S** sempre à mão logo abaixo da abertura (sem cair para o fundo da quilha).
  2. Posicione a moldura pronta a seco sobre o furo `58 × 28 mm` do convés (com a **gaveta em `"L"` virada para fora/estibordo** e os **2 prisioneiros `M2.5` virados para dentro/mastro**), risque o contorno a lápis, **lixe a tinta vermelha na pista de colagem com lixa 320/400**, lixe a base inferior da moldura e limpe ambas com álcool isopropílico.
  3. Aplique um cordão contínuo generoso de **epóxi bicomponente (ou selante estrutural híbrido tipo Fix All / PU40 marítimo)** na face inferior da moldura, assente alinhada sobre o furo `58 × 28 mm` e pressione uniformemente, limpando excessos internos com cotonete para não diminuir a janela livre. Aguarde **24 horas de cura total**.

### 5.5 ✅ Portão de Verificação da Etapa 5
- [ ] **Teste cinemático sem ferramentas:** A tampa entra inclinada na gaveta `"L"`, desce livre nos 2 prisioneiros `M2.5` e fecha comprimindo a gaxeta de silicone com apenas 3 voltas de dedo nas 2 porcas manuais + arruelas de borracha.
- [ ] **Regra operacional permanente:** Nunca carregar a LiPo 2S com a tampa fechada — abrir em 5 segundos, puxar o `JST-XH`, carregar balanceado fora/ventilado, guardar o conector no velcro e fechar!

---

## Etapa 6 — Micro-Biruta Não-Magnética "Sem Furo" (`Pórtico Duplo Mancal + AS5600`)

### 6.1 Fundamento Físico e Mecânico: As 4 Regras que Fazem a Biruta Funcionar de Primeira

> [!CAUTION]
> **DUAS ARMADILHAS FÍSICAS FATAIS A EVITAR NA MONTAGEM DA BIRUTA:**
> 1. **NADA atravessa o ímã (e jamais tente furar neodímio):** O ímã diametral padrão do `AS5600` (`Ø 6,0 × 2,5 mm`) é um **disco maciço sem furo**. Neodímio sinterizado (`NdFeB`) é cerâmico/frágil como vidro e pirofórico (estilhaça, solta faísca e perde o magnetismo se furado). Na arquitetura correta abaixo, o ímã maciço vai **colado inteiro de topo na ponta inferior do eixo giratório**, ficando suspenso no ar `~0,6 mm` acima do convés liso!
> 2. **PROIBIDO usar agulhas de costura, alfinetes, pregos ou micro-rolamentos comuns de aço:** Agulhas de costura — **mesmo as vendidas como "aço inox"** — são fabricadas em **aço martensítico temperado (`AISI 420` ou aço alto-carbono)** para terem dureza na ponta, sendo **fortemente ferromagnéticas**! Se houver uma agulha ou eixo de aço perto do ímã `Ø 6 × 2,5 mm`, o ímã puxa o aço lateralmente (`> 50 gf`), **trava o giro por atrito magnético** em ventos fracos e ainda "curto-circuita" as linhas de campo antes de chegarem ao `AS5600`! O eixo precisa ter **permeabilidade magnética nula ($\mu_r \approx 1,0$): Cobre, Latão ou Fibra de Vidro/Carbono**.

1. **Pórtico Fixo em `"Π"` de Duplo Mancal Coaxial (Rotor 100% Cativo e Sem Jogo):**
   - Em vez de apoiar o ímã sobre uma base plástica (o que afastaria demais o ímã do sensor!), deixamos um **círculo central de `Ø 10,0 mm` do convés totalmente livre** sobre o `AS5600` (`X = 25,0 mm`). Assim, a distância total entre a face inferior do ímã e o topo do chip `AS5600` colado por dentro da balsa é de apenas **`~2,6 mm`** (`2,0 mm` da madeira + `0,6 mm` de folga de ar) — **exatamente dentro da janela ótima oficial de `0,5 a 3,0 mm` do datasheet do `AS5600`**!
   - Por cima desse vão livre passa um pequeno **Pórtico em `"Π"` (`18,0 × 10,0 × 18,0 mm`)** colado apenas pelos dois pés laterais, contendo **dois furos guia coaxiais de `Ø 1,8 mm`** (`Z = +7 mm` e `Z = +17 mm`). Como o **ímã (`Ø 6,0 mm`)** fica abaixo da travessa inferior e a **miçanga de vidro (`Ø 3,0 mm`) + haste** ficam acima da travessa superior, **o rotor é 100% cativo**: não cai se o barco virar `90°` e não voa fora em rajadas de `15 nós`!
2. **Mancal Axial de Miçanga de Vidro Polido (`τ_atrito ≈ 1,6 µN·m`):**
   - O peso minúsculo do conjunto giratório (`~1,7 g`) apoia-se verticalmente sobre uma **micro-miçanga redonda de vidro liso (`Ø 3,0 mm`)** deslizando na face polida de policarbonato da travessa superior ($\mu \approx 0,12$, raio efetivo `< 0,9 mm`). Em uma brisa leve de apenas `3 nós` (`1,5 m/s`), um desvio de `5°` na aleta de `Tyvek®` gera `~15,2 µN·m` de torque aerodinâmico (**~9,5× maior que o atrito!**), respondendo abaixo de `1°`!
3. **Geometria Diametral (`N|S` lateral) e Equilíbrio de Gravidade (`CG = 0,0 mm`):**
   - Os sensores Hall do `AS5600` leem o campo magnético horizontal ($B_x, B_y$): somente um **ímã diametral** (Norte de um lado, Sul do outro) gira o vetor ao rodar `360°`.
   - Igualando o momento do contrapeso dianteiro ao da cauda ($m_{\text{contrapeso}} \cdot 15\text{ mm} = m_{\text{cauda}} \cdot d_{\text{cauda}}$), o Centro de Gravidade cai exatamente na linha de centro do eixo vertical, tornando a biruta **100% imune aos `25°` de adernamento do casco**!

![Prancha 07/08 — Micro-Biruta Não-Magnética Sem Furo (Pórtico Duplo Mancal + AS5600)](images/cad_07_biruta_magnetica_as5600.svg)

### 6.2 Tabela Paramétrica de Peças da Micro-Biruta (`Massa Giratória ~1,7 g | Total < 3,0 g`)

| Código / Peça | Material Recomendado | Dimensão Exata | Função Mecânica |
| :--- | :--- | :---: | :--- |
| **Travessas Guia (`2×`)** | Policarbonato / Acrílico / PVC `2,0 mm` | **`18,0 × 10,0 × 2,0 mm`**<br>Furo central **`Ø 1,8 mm`** | Mancais radiais inferior (`Z = +6..8 mm`) e superior (`Z = +16..18 mm`) furados juntos |
| **Pilares Inferiores (`2×`)** | `3` camadas empilhadas da chapa `2,0 mm` | **`4,0 × 10,0 mm` × alt. `6,0 mm`** | Pés laterais esq./dir.; deixam **túnel livre central de `10,0 × 6,0 mm`** para o ímã `Ø 6,0 mm` |
| **Pilares Superiores (`2×`)** | `4` camadas empilhadas da chapa `2,0 mm` | **`4,0 × 10,0 mm` × alt. `8,0 mm`** | Espaçam as duas travessas em `10,0 mm` centro-a-centro (elimina inclinação do eixo) |
| **Eixo Vertical Giratório** | **Fio Cobre rígido `1,5 mm²` (`Ø 1,38`)**, Latão `Ø 1,5` ou Fibra de Vidro `Ø 1,5` | **`Ø 1,4–1,5 mm × 23,0 mm`** | **100% não-magnético** (atração zero no ímã!), retilíneo e polido com lixa `1200` |
| **Disco Centrador + Luva** | Plástico blister fino `0,5 mm` + termo-retrátil `Ø 6 mm` | **`Ø 6,0 × 0,5 mm`** (furo `Ø 1,5`) + anel `3 mm` | Une a ponta inferior plana do eixo ao **topo plano do ímã maciço** com `28 mm²` de área |
| **Ímã Diametral Maciço** | `NdFeB` **diametral** (do kit `AS5600`) | **`Ø 6,0 × 2,5 mm`** *(sem furo!)* | Suspenso a **`0,6 mm`** acima do convés liso (`Gap total chip ↔ ímã ≈ 2,6 mm`) |
| **Mancal Axial (Colar)** | **Miçanga de vidro liso** *(ou anel `PTFE`)* | **`Ø ~3,0 mm`** (furo `~1,6 mm`) | Apoia sobre a travessa superior sustentando o rotor sem deixar o ímã raspar no convés |
| **Haste + Aleta + Peso** | Vareta `Ø 1,0 × 60 mm` + `Tyvek®` + Solda | Frente **`15,0 mm`** \| Trás **`45,0 mm`**<br>Aleta **`35,0 × 18,0 mm`** | Lê o vento aparente com `CG` perfeitamente centrado no eixo |

![Prancha 08/08 — Gabarito de Peças e Sequência de Montagem da Biruta em 4 Passos](images/cad_08_biruta_portico_passo_a_passo.svg)

### 6.3 Passo a Passo Detalhado de Bancada (Os 4 Passos da Prancha 08/08)

- **Passo 6.1 — Testes Obrigatórios de 5 Segundos (Eixo Não-Magnético & Ímã Diametral):**
  1. **Teste do Eixo:** Encoste o pedacinho de eixo escolhido (`23 mm` de fio rígido de cobre `1,5 mm²` desencapado, arame de latão ou fibra de vidro) diretamente na lateral do ímã de neodímio: **a força de atração deve ser ZERO absoluto**! *(Se sentir qualquer "puxão" magnético, descarte o material — é aço!).*
     - *Como deixar um fio de cobre `1,5 mm²` 100% reto feito agulha de relógio:* Desencape `4 cm` de fio elétrico sólido `1,5 mm²`, apoie sobre uma mesa dura e **role-o para frente e para trás pressionando com uma régua de madeira/acrílico plana por 20 segundos** — ele sai perfeitamente cilíndrico e retilíneo! Corte com `23,0 mm`, tire a rebarba plana das pontas com lima fina e dê polimento espelhado girando em lixa d'água `600 → 1200`.
  2. **Teste do Ímã Diametral:** Com o barco ligado e `🧭 CALIBRAR` aberto no celular, pouse o ímã deitado sobre a marcação `X = 25,0 mm` na proa e gire-o no lugar: confirme **`Ímã: IDEAL OK`** e `AWA` girando suavemente nos `360°`.

- **Passo 6.2 — Colar o Eixo de Topo no Ímã Maciço (Sem Furar o Ímã — Passo 1 da Prancha 08):**
  1. Recorte de uma embalagem transparente fina (blister de pilha/remédio, `~0,4–0,5 mm`) um disquinho de **`Ø 6,0 mm`** (use o próprio ímã como molde!) e faça um furinho central justo de **`Ø 1,4–1,5 mm`** bem no meio dele.
  2. Encaixe a ponta inferior do eixo de `23,0 mm` nesse furinho de modo que a ponta fique **rente à face inferior do disquinho plástico** (sem passar para baixo!), travando por cima com uma micro-gota de epóxi mantendo `90°` de esquadro.
  3. Misture uma gotinha mínima de epóxi, passe na **face superior plana do ímã maciço `Ø 6,0 × 2,5 mm`** e cole o disquinho plástico `Ø 6,0 mm` alinhando borda com borda nos dedos.
  4. Para blindar mecanicamente a união e centrar automaticamente, vista um anelzinho de **`3,5 mm` de tubo termo-retrátil `Ø 6 mm`** abraçando a lateral do ímã e a borda do disquinho e dê um toque rápido de calor (afastado, `< 2 segundos`, pois neodímio não deve passar de `80 °C`!). Você agora tem um conjunto **"pirulito invertido"** sólido, concêntrico e impossível de descolar.

- **Passo 6.3 — Construir o Pórtico em `"Π"` com a Broca-Gabarito `Ø 1,8 mm` (Passo 2 da Prancha 08):**
  1. Na sobra da chapa plana de `2,0 mm` (policarbonato/acrílico/PVC), corte **`2` retângulos de `18,0 × 10,0 mm`** (Travessas Superior e Inferior).
  2. **Truque de concentricidade `0,00 mm`:** Junte as duas plaquinhas `18 × 10 mm` perfeitamente alinhadas, prenda as bordas com fita crepe, marque o centro exato (`9,0 × 5,0 mm`) e **fure as duas JUNTAS de uma só vez** com broca piloto `1,5 mm` seguida da broca **`Ø 1,8 mm`**, tirando qualquer micro-rebarba do furo para ficar bem liso.
  3. Corte na mesma chapa de `2,0 mm` **`14` retângulos pequenos de `4,0 × 10,0 mm`** (ou `2` bloquinhos de `4 × 10 × 6,0 mm` e `2` bloquinhos de `4 × 10 × 8,0 mm`):
     - Cole `3` camadas (`3 × 2,0 = 6,0 mm`) formando o **Pilar Inferior Esquerdo** e `3` camadas formando o **Pilar Inferior Direito**.
     - Cole `4` camadas (`4 × 2,0 = 8,0 mm`) formando o **Pilar Superior Esquerdo** e `4` camadas formando o **Pilar Superior Direito**.
  4. **Montagem guiada pela broca:** Introduza a **haste cilíndrica lisa traseira da própria broca de `1,8 mm`** atravessando o furo da Travessa Superior e o furo da Travessa Inferior! Com a broca mantendo os dois furos `100%` alinhados, cole os dois pilares de `8,0 mm` nas extremidades entre as duas travessas e os dois pilares de `6,0 mm` por baixo das extremidades da travessa inferior (deixando o **túnel livre de `10,0 mm` no centro**!).
  5. Após a cura da cola, **puxe a broca `1,8 mm` para fora**: os dois mancais estão matematicamente coaxiais!

- **Passo 6.4 — Inserção Cativa com Cartão-Calço de `0,6 mm` e Miçanga de Vidro (Passo 3 da Prancha 08):**
  1. Apoie o Pórtico em pé sobre uma mesa plana e deslize por baixo, no centro do túnel de `10,0 mm`, uma tirinha de **cartão plástico liso de `~0,6 mm` de espessura** (`0,5 a 0,7 mm`, ex.: cartão bancário velho `0,76 mm` ou tampa plástica `0,55 mm`).
  2. Introduza a ponta livre do eixo (que já está colado ao ímã!) **de baixo para cima** passando pelo furo inferior `Ø 1,8 mm` e pelo furo superior `Ø 1,8 mm`, até a **face inferior do ímã pousar em cima do cartão-calço de `0,6 mm`**.
  3. Na ponta do eixo que saiu lá em cima da Travessa Superior (`~5 mm` expostos), ensarte a **micro-miçanga redonda de vidro polido `Ø ~3,0 mm`** (ou um anelzinho liso de `2 mm` cortado de tubo de Teflon/carga de caneta).
  4. Com o ímã apoiado no cartão-calço embaixo e a miçanga apoiada solta na Travessa Superior, cole a **haste horizontal da biruta (`60 mm`)** (ou um micro-anel batente de termo-retrátil) no topo do eixo **deixando uma folguinha vertical mínima de um fio de cabelo (`~0,1–0,2 mm`) acima da miçanga** para não "apertar/frear" o sanduíche (**cuidado para não deixar cair cola na miçanga nem na travessa!**).
  5. Assim que a cola do topo firmar, **puxe o cartão-calço lateralmente para fora**: o eixo descerá apenas aquele `0,1 mm`, ficando apoiado exclusivamente na miçanga de vidro polido com o **ímã suspenso no ar a exatos `~0,5–0,6 mm` acima da base**! Dê um peteleco leve na haste: ela deve girar várias voltas livremente sem raspar em nada!

- **Passo 6.5 — Aleta `Tyvek®`, Balanceamento a `35°` e Colagem na Proa (`X = 25,0 mm` — Passo 4 da Prancha 08):**
  1. Na extremidade traseira da haste (`45,0 mm` do eixo), cole verticalmente a aleta de **`Tyvek®` (`35,0 × 18,0 mm`)**.
  2. Na extremidade dianteira (`15,0 mm` à frente do eixo), enrole `3 a 5` espiraizinhas de fio de estanho de solda.
  3. **Teste de Ouro do Equilíbrio Estático (`CG = 0,0 mm`):** Segurando o Pórtico na mão em ambiente sem vento, incline-o **`35°` para a esquerda e `35°` para a direita**:
     - Se a cauda de `Tyvek®` girar para o lado mais baixo, adicione `+0,5 volta` de solda na frente (ou chegue a solda `1 mm` para a ponta).
     - Se a frente cair para o lado mais baixo, corte `1 mm` de solda.
     - Quando a biruta **ficar parada em qualquer ângulo mesmo inclinada a `35°`**, pingue `0,1 gota` de cola na solda para travar!
  4. **Colagem Final no Convés (Sem Furo):** Ligue o barco e o App v4.0 em `🧭 CALIBRAR`. Posicione o Pórtico pronto sobre a marcação `X = 25,0 mm` na proa (com as colunas laterais a bombordo e estibordo para o túnel ficar aberto de proa a popa, deixando escoar qualquer respingo de onda!). Confirme na tela **`AS5600: OK | Ímã: IDEAL OK`** em todo o giro de `360°`. Lixe levemente apenas os dois retângulos de `4 × 10 mm` onde apoiam os **dois pés laterais** (mantendo o centro `Ø 10 mm` sob o ímã limpo e sem excesso de cola!) e cole os dois pés com **epóxi bicomponente**.

### 6.4 ✅ Portão de Verificação da Etapa 6
- [ ] **Zero magnetismo parasita:** Soprando bem de leve a `40 cm` de distância, a biruta alinha suave e continuamente sem "degraus" nem posições viciadas onde queira parar.
- [ ] **Rotor 100% cativo:** Virando a proa de lado a `90°`, o eixo não escapa do pórtico e o ímã nunca raspa no convés.
- [ ] **App v4.0 (`🧭 CALIBRAR`):** `AS5600: OK | Ímã: IDEAL OK` em `360°` e variação espontânea `< ±3°` ao inclinar o casco estático a `35°`.

---

## Etapa 7 — Calibração Eletrônica Completa (`EEPROM`) e Teste Hidrostático `30°`

Com toda a física e estanqueidade concluídas, execute esta sequência **uma única vez** para gravar os parâmetros matemáticos reais do seu casco na memória não-volátil `EEPROM` do Arduino Nano (protegida por `CRC8`):

### 7.1 Passo a Passo de Calibração no App Android v4.0 (`🧭 CALIBRAR`)

- **Passo 7.1 — Nivelamento Hidroestático da IMU (`Roll = 0,0°`, `Pitch = 0,0°`):**
  1. Coloque o veleiro flutuando livremente em uma banheira/caixa d'água calma sem vento (ou nivelado no berço com nível de bolha na linha do convés).
  2. Ligue o barco, aguarde `5 segundos` sem tocar nele (para estabilizar o bias do giroscópio) e, em **`🧭 CALIBRAR`**, toque em **`Nivelar IMU (0°)`**.
  3. Confira que `Roll` e `Pitch` passaram para `0,0° ± 0,3°`.
- **Passo 7.2 — Zero de Proa da Micro-Biruta (`AWA = 0°`):**
  1. Alinhe visualmente a biruta exatamente no eixo longitudinal do casco (**contrapeso apontando para o bico da proa** e **aleta `Tyvek®` apontando para o mastro**, como se o vento viesse reto de frente pela proa).
  2. Toque em **`Zerar Biruta (Proa)`** → confirme `AWA: 0°`.
- **Passo 7.3 — Verificação e Ajuste dos 4 Sentidos de Eixo (Sem Descolar Placas!):**
  Faça os 4 testes rápidos abaixo olhando para o Cockpit Naval do App e ajuste as caixas em `Eixos & Sintonia` se algum estiver invertido pela orientação em que a placa foi colada:
  1. **Teste `Roll` (Adernamento):** Incline o barco para **Estibordo (direita, visto de popa para proa)** $\longrightarrow$ o arco do clinômetro e o número de `Roll` devem ficar **positivos (`+15°`)**. Se ficarem negativos, marque **`Inv Roll`** (e se o `Roll` só mexer quando você levanta a proa, marque **`IMU 90°`**).
  2. **Teste `GiroZ`:** Gire a proa do barco no sentido **horário** (da proa para estibordo) $\longrightarrow$ o rumo `HDG` deve **aumentar** (`010° → 040°`). Se diminuir, marque **`Inv Giro`**.
  3. **Teste `Biruta` (`AWA`):** Sopre ou empurre o vento vindo de **Estibordo (direita do barco)** (cauda da biruta indo para bombordo) $\longrightarrow$ o ponteiro ciano e `AWA` devem marcar **positivo (`+45°`, `+90°`)**. Se marcar negativo, marque **`Inv Biruta`**.
  4. **Teste `Leme do Piloto`:** Toque em **`🧭 RUMO`** na tela principal (travando a proa atual) e gire o casco com a mão **`20°` para a esquerda (bombordo)** $\longrightarrow$ o servo do leme deve deflectir a pá do leme **para a direita (estibordo)** para trazer a proa de volta! Se o leme virar para o lado que piora o erro, marque **`Inv Leme`**.
  5. Se alterou qualquer caixa, toque em **`SALVAR CONFIGURAÇÕES NO BARCO`** (aguarde o Toast confirmando gravação via `ACK`).
- **Passo 7.4 — Calibração Magnética 3D `360°` da Bússola (`Hard-Iron` & `Soft-Iron`):**
  1. Afaste-se `≥ 1,5 m` de mesas de ferro, caixas de som, notebooks ou ferramentas metálicas (faça em pé no quintal/varanda segurando o celular/barco).
  2. Em `🧭 CALIBRAR`, toque em **`Iniciar Bússola 360°`** (a pílula `MAG` ficará âmbar).
  3. Segurando o barco pelo casco (longe da proa), gire-o lentamente por **`12 a 15 segundos`**: dê **2 voltas completas de `360°` na horizontal** e **1 volta inclinando `±30°` para bombordo/estibordo e proa/popa** (movimento suave em `"8"`).
  4. Toque no mesmo botão (agora **`Salvar Bússola 360°`**): o Arduino calcula os centros e escalas dos 3 eixos e grava na `EEPROM`.
- **Passo 7.5 — Cancelamento Harmônico do Ímã da Biruta (`360°` com Casco Imóvel):**
  1. Apoie o barco **totalmente imóvel** sobre uma superfície não metálica (madeira/plástico).
  2. Toque em **`Iniciar Harmônica Biruta 360°`**.
  3. Sem mexer o casco nem `1 mm`, sopre suavemente ou use um palito de madeira para girar **apenas a biruta em `2` ou `3` voltas lentas completas (`360°`)** durante `~8 segundos`.
  4. Toque em **`Salvar Harmônica Biruta`**: qualquer desvio residual que o ímã da biruta causava na bússola é modelado em seno/cosseno e subtraído em tempo real!

### 7.2 Protocolo Final de Estanqueidade na Água (Obrigatório Antes do Lago)

1. Feche a tampa transparente de estibordo encaixando na aba em `"L"` e apertando com os dedos as 2 porcas `M2.5` sobre as arruelas de borracha.
2. Em uma banheira, piscina ou caixa d'água limpa, coloque o barco na água (verifique que ele flutua aprumado com `~19–20 mm` de borda livre).
3. Com a mão no mastro, **incline o barco lateralmente até `30°–35°` para Estibordo por `2 minutos` contínuos** (mergulhando completamente a aba-gaveta em `"L"` e a tampa transparente debaixo d'água!), e depois **`30°–35°` para Bombordo por `1 minuto`** (mergulhando o capuz de silicone da chave `KCD11`), movimentando o leme pelo celular durante o teste.
4. Retire o barco, seque o exterior do convés com toalha antes de abrir a tampa, solte as 2 porcas manuais e inspecione o interior com papel absorvente seco: **resultado exigido = `0` gotas de água**.

---

## 8. Referência Rápida de Diagnóstico Pós-Montagem

| Sintoma Observado na Bancada | Causa Física Imediata | Correção Exata |
| :--- | :--- | :--- |
| Pílulas `IMU`, `MAG` e `VENTO` todas cinzas (mas bateria aparece) | `SDA` (`A4`) e `SCL` (`A5`) trocados entre si no Nano | Inverter os fios conectados em `A4` e `A5` |
| Apenas `VENTO` cinza (`AS5600: OFF`) | Falta de `3,3 V` ou `GND` na placa branca `AS5600` | Medir `3,30 V` entre `VCC` e `GND` diretamente nos pads do `AS5600` |
| `AS5600: OK`, porém `Ímã: FRACO` | Espessura balsa + cola `> 4,0 mm` ou ímã desalinhado do chip | Checar alinhamento sobre o CI preto de 8 pinos ou usar ímã diametral `Ø 8 × 2 mm` |
| `AS5600: OK | Ímã: IDEAL OK`, mas `AWA` não gira `360°` | Ímã instalado é **axial** (comum) em vez de **diametral** | Trocar pelo disco de neodímio **diametralmente magnetizado** (Prancha 07) |
| Em `🧭 RUMO`, o barco foge do rumo em vez de corrigir | Polaridade mecânica do servo do leme oposta ao padrão | Marcar **`Inv Leme`** em `🧭 CALIBRAR` e clicar em `SALVAR CONFIGURAÇÕES` |
| Em `Auto-Vela`, a vela folga quando você orça contra o vento | Biruta não zerada na proa (`0°` ficou na popa `180°`) | Alinhar contrapeso para a proa/aleta para trás e clicar em **`Zerar Biruta (Proa)`** |
