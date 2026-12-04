# 🛠️ Guia Completo de Montagem Passo a Passo — Veleiro RC (Parte 4 + Nível 2 + Biruta AS5600)

Este guia unifica **em ordem cronológica única de bancada** todas as pendências físicas da **Parte 4 da Auditoria** (chave geral, furo de bombordo, graxa retrógrada do leme, escotilha IP68 de estibordo e blindagem do bastão TX) com a **instalação elétrica e mecânica dos sensores Nível 2 (`MPU6050` + `QMC5883L` + biruta magnética sem furo `AS5600`)** e a calibração no App v4.0.

> [!IMPORTANT]
> **Por que seguir exatamente esta Ordem Ouro das 7 Etapas?**
> 1. **Fiação com os 2 furos abertos:** Você instala os sensores I2C e corrige a chave geral *antes* de fechar os furos de bombordo (`27 × 25 mm`) e estibordo (`58 × 28 mm`), trabalhando com folga pelas duas aberturas.
> 2. **Graxa no leme antes da escotilha e da biruta:** Ao injetar a graxa por baixo da popa, a escotilha de estibordo precisa estar **aberta** (para o ar interno escapar sem criar bolhas) e o convés da proa precisa estar **liso** (sem a biruta externa) para você poder virar o casco de cabeça para baixo sem amassar a agulha.
> 3. **Biruta por último:** Depois que o casco não precisa mais virar de cabeça para baixo, você cola e balanceia a micro-biruta na proa e parte para a calibração final no App.

```mermaid
flowchart LR
    E1["1. Software v16/v4<br/>+ Bastão TX"] --> E2["2. Chave Antes do Divisor<br/>+ I2C (MPU, MAG, AS5600)<br/>c/ 2 Furos Abertos"]
    E2 --> E3["3. Fechar Furo Bombordo<br/>Sub-placa + KCD11 IP67"]
    E3 --> E4["4. Graxa Leme por Baixo<br/>(Estibordo Aberto,<br/>Proa Lisa)"]
    E4 --> E5["5. Escotilha IP68 Externa<br/>Estibordo (Aba-Gaveta<br/>+ ePTFE)"]
    E5 --> E6["6. Micro-Biruta Externa<br/>na Proa + Contrapeso"]
    E6 --> E7["7. Calibração App v4.0<br/>+ Teste Imersão 30°"]
```

---

## 0. Lista de Materiais e Ferramentas

### Eletrônica (Nível 2 + TX)
- `1×` Módulo **MPU6050 (GY-521)** — acelerômetro e giroscópio 6 eixos (`5 V`, barramento I2C).
- `1×` Módulo **QMC5883L (GY-271)** — bússola digital 3 eixos (`5 V`, barramento I2C).
- `1×` Módulo **AS5600** (placa branca comum) + **`1×` ímã diametral de neodímio** (`6 × 2 mm` ou `8 × 2 mm`, obrigatoriamente *diametralmente magnetizado*).
- Fios finos flexíveis (`AWG 28–30`) para ligar os módulos I2C ao Arduino Nano.
- `1×` Capacitor eletrolítico **`100 µF` a `470 µF` (`10 V` ou `16 V`)** para o bastão TX USB OTG.
- `1×` Capacitor cerâmico **`100 nF`** (entre `A0` e `GND` do Arduino Nano, se ainda não instalado).
- *(Opcional RF)* `16,4 cm` de fio rígido fino/esmaltado para radial no topo do mastro (+3 dB).

### Vedação, Mecânica Artesanal & Biruta (Sem Impressora 3D)
- **Policarbonato / Acrílico / PVC rígido `2–3 mm`** para a sub-placa de bombordo, moldura base de estibordo, aba-gaveta em "L" e tampa transparente (`2 mm`).
- **Chave gangorra `KCD11` (`19,2 × 13,0 mm`)** + **capuz de silicone estanque IP67** específico para `KCD11`.
- **`2×` Parafusos inox `M2.5 × 10 mm` cabeça chata** + **`2×` porcas borboleta/recartilhadas inox `M2.5`** + **`2×` arruelas de borracha/silicone**.
- **Silicone neutro ou acético** + **filme plástico PVC de cozinha** (para moldar a gaxeta da escotilha na bancada).
- **Membrana adesiva hidrofóbica `ePTFE`** (disco respirador para o furo de `3–4 mm` na tampa).
- **Resina epóxi bicomponente** + **cianoacrilato (Super Bonder)** + **álcool isopropílico** + **lixa grão 400–600**.
- **Graxa de Silicone Dielétrica `NLGI #2`** (>200 °C) ou **Graxa Náutica com `PTFE`** (>190 °C) — **NUNCA usar vaselina pura**.
- **`1×` Seringa de `1 mL` ou `3 mL`** + **`1×` cânula plástica flexível de cateter intravenoso `20G` ou `22G`** (descartar a agulha metálica) + **micro anel de tubo de silicone (`DI ~1,5 mm`)** ou micro O-ring.
- **Para a Micro-Biruta:** disco plástico `Ø 12 mm`, agulha inox `Ø 0,6–0,8 mm` (`~18 mm` útil), tubinho capilar plástico/PTFE fechado no topo (ex.: haste de cotonete esticada ou carga de caneta fina), retalho de **`Tyvek®`** (`35 × 18 mm`) e pedacinho de fio de solda/arame para o contrapeso dianteiro.
- Ferro de solda, solda, termo-retrátil transparente e comum, estilete/serrinha fina e brocas (`2,5 mm` e `3,0–4,0 mm`).

---

## Etapa 1 — Bancada Fora do Casco: Software (v16.0 / v4.0) e Bastão TX USB OTG

Faça tudo isso na mesa antes de mexer no casco:

1. **Gravar Firmware v16.0 no Arduino Nano:**
   - Abra [Veleiro.ino](file:///C:/Users/souza/Veleiro/ArduinoEmbarcado/Veleiro/Veleiro.ino) na Arduino IDE (ou `arduino-cli`), selecione `Arduino Nano` (`ATmega328P` ou `Old Bootloader`) e grave.
   - *Nota:* O firmware v16.0 funciona perfeitamente mesmo antes de você soldar os sensores (detecção Plug-and-Play).
2. **Instalar App Android v4.0:**
   - Instale o APK [ControleVeleiroV4.apk](file:///C:/Users/souza/Veleiro/ControleCelular/ControleVeleiroV4.apk) no smartphone.
3. **Blindagem do Bastão Transmissor USB OTG (Auditoria Parte 5.2):**
   - **Capacitor de reserva:** Solde o capacitor eletrolítico de **`100 µF` a `470 µF` (`10 V+`)** diretamente nos pinos **`VCC` (+)** e **`GND` (-)** do módulo HC-12 do bastão TX (atenção à polaridade da faixa `-` no `GND`). Isso evita micro-quedas na porta OTG durante picos de 100 mA.
   - **Remover jumpers Dupont e fita crepe:** Substitua os cabinhos soltos entre o adaptador USB (`CH340`/`CP2102`) e o HC-12 por fios curtos soldados diretamente (`TX → RXD`, `RX → TXD`, `5V → VCC`, `GND → GND`) e imobilize com cola quente/epóxi + termo-retrátil.
   - **Proteger a mola helicoidal:** Endireite com delicadeza a mola de 433 MHz soldada no pad `ANT` e vista com **tubo termo-retrátil transparente** ou cápsula plástica leve (**sem metal**).
4. *(Opcional recomendado para o mastro)* Soldar um fio fino de **`16,4 cm`** na malha externa do cabo coaxial `RG174` lá no topo do mastro (55 cm), descendo esticado rente ao mastro, formando um dipolo assimétrico (+3 dB no link).

---

## Etapa 2 — Correção da Chave Geral + Instalação I2C dos 3 Sensores (Com os 2 Furos Abertos!)

Aproveite que os dois furos dianteiros — bombordo (`27 × 25 mm`) e estibordo (`58 × 28 mm`) — estão abertos para acessar o interior com folga.

### 2.1 Correção Elétrica Obrigatória da Chave Geral (Auditoria Parte 4.2.3)
Como a bateria LiPo 2S permanece **fixa** dentro do casco:
- Garanta que o fio **`+` da bateria** vá **primeiro** para um terminal da chave gangorra `KCD11` e, **só depois da chave**, alimente:
  1. Entrada `IN+` do **Buck 1 (`6,0 V` — Servos)**;
  2. Entrada `IN+` do **Buck 2 (`5,0 V` — Arduino, HC-12, LEDs, MPU6050, QMC5883L)**;
  3. Resistor de **`100 kΩ`** do divisor de tensão que vai para o pino **`A0`**.
- **Por quê?** Se o divisor `100k/10k` ficar ligado antes da chave, ele consome `~73 µA` contínuos (`~53 mAh/mês`) mesmo desligado e pode matar a LiPo em repouso.
- Confirme também o capacitor cerâmico de **`100 nF`** entre `A0` e `GND`. *(Opcional: meça a bateria cheia com multímetro e compare com o App; se houver diferença >0,05 V, ajuste `tensaoRefInterna` em `Veleiro.ino`).*

### 2.2 Esquema e Tabela de Fiação I2C (Regra Crítica do `AS5600`!)

> [!CAUTION]
> **ATENÇÃO MÁXIMA NA ALIMENTAÇÃO DO `AS5600`:**
> O chip `AS5600` suporta no máximo **3,6 V**! Na maioria dos módulos brancos vendidos no mercado, o resistor **`R1` (`0 Ω`)** vem soldado de fábrica ligando o pino `VCC` direto ao rail de 3,3 V do chip — portanto, **NUNCA ligue o `VCC` do `AS5600` nos `5,0 V`** sem antes remover `R1` ou confirmar presença de regulador LDO onboard.
> **Solução segura e zero trabalho:** Ligue o `VCC` do módulo `AS5600` direto no pino **`3V3` (`3.3V`) do próprio Arduino Nano** (o `AS5600` consome apenas `~1,5 mA`, muito abaixo do limite de `~50 mA` do regulador interno do Nano). Já o `GY-521 (MPU6050)` e o `GY-271 (QMC5883L)` possuem regulador LDO 3,3 V próprio na placa e devem ser ligados no **`5V` (Buck 2)**.

```mermaid
flowchart LR
    Nano["Arduino Nano<br/>(5V do Buck 2)"]
    MPU["MPU6050 (GY-521)<br/>Fundo Interno Centro"]
    MAG["QMC5883L (GY-271)<br/>x ≈ 12-14 cm da Proa"]
    AS["AS5600 (Placa Branca)<br/>Sob Teto da Proa (x ≈ 2,5 cm)"]

    Nano -- "5V (Buck 2)" --> MPU
    Nano -- "5V (Buck 2)" --> MAG
    Nano -- "Pino 3V3 (3.3V!)" --> AS

    Nano <-- "A4 (SDA) + A5 (SCL)<br/>(Pull-up interno 5V OFF)" --> MPU
    Nano <-- "A4 (SDA) + A5 (SCL)" --> MAG
    Nano <-- "A4 (SDA) + A5 (SCL)" --> AS

    GND["GND Comum"] --- Nano
    GND --- MPU
    GND --- MAG
    GND --- AS
    AS -- "Pino DIR -> GND" --> GND
```

| Módulo | `VCC` | `GND` | `SDA` | `SCL` | Pinos Extras |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **`MPU6050` (GY-521)** | **`5V` (Buck 2)** | `GND` | `A4` | `A5` | `AD0`, `INT`, `XDA`, `XCL` livres |
| **`QMC5883L` (GY-271)** | **`5V` (Buck 2)** | `GND` | `A4` | `A5` | `DRDY` livre |
| **`AS5600` (Placa Branca)** | **`3V3` do Nano (`3.3V`)** | `GND` | `A4` | `A5` | **`DIR` → `GND`** \| `OUT`/`GPO` livres |

*(Dica de solda: faça um pequeno "barramento" em Y ou mini-hub soldado e isolado com termo-retrátil para juntar os três `SDA` em `A4`, os três `SCL` em `A5` e os terras em `GND`.)*

### 2.3 Posicionamento Interno & Teste Ao Vivo Antes de Colar Definitivo

1. **Teste elétrico imediato:** Ligue o barco na bancada (ainda com os sensores soltos fora/dentro), conecte o App v4.0 e verifique na barra superior se as três pílulas **`IMU`**, **`MAG`** e **`VENTO`** acenderam em **verde** (ou **`VENTO` vermelho/âmbar** antes de aproximar o ímã).
2. **`AS5600` (Biruta sem furo — no teto interno da proa):**
   - Posição alvo: face inferior do convés da proa em **`x ≈ 2,5 cm`** da ponta da proa (bem à vante do gancho do estai de proa, onde a retranca da bujona nunca alcança).
   - **Teste do ímã antes da cola curar:** Abra `🧭 CALIBRAR` no App v4.0, encoste o `AS5600` por baixo da balsa de proa (chip voltado para cima, contra a madeira) e segure o **ímã diametral `6×2 mm`** por cima do convés. Veja o diagnóstico ao vivo até ler **`Ímã: IDEAL OK`**. Marque o centro exato por cima do convés com um pontinho de caneta permanente! Cole o `AS5600` internamente com epóxi ou cola quente/silicone firme (sem cobrir os contatos com cola condutiva).
3. **`QMC5883L` (Bússola 3D — afastada do motor e do ímã):**
   - Posicione entre **`x ≈ 12 cm` e `14 cm` da proa** (à vante da base do mastro a `17,3 cm`), longe do servo `MG996R` (ímãs fortes e corrente até 2,5 A) e longe do ímã da biruta lá na ponta da proa (`≥ 10–12 cm`). Cole plano e paralelo ao casco com silicone neutro ou fita VHB + pingo de epóxi.
4. **`MPU6050` (IMU 6-DOF):**
   - Cole bem plano no fundo interno do casco, próximo ao centro longitudinal, com os lados alinhados à proa-popa (se precisar girar 90° por espaço, não tem problema: basta marcar `IMU 90°` ou `Inv Roll`/`Inv Giro` depois no App!).

---

## Etapa 3 — Fechamento Estanque do Furo de Bombordo (`27 × 25 mm` — Parte 4.2)

1. Corte uma **sub-placa rígida** de PVC, acrílico ou policarbonato de **`~34 × 32 mm`** (espessura `2–3 mm`).
2. Abra no centro da sub-placa o rasgo retangular exato da chave `KCD11`: **`19,2 × 13,0 mm`**.
3. Passe os fios da chave corrigida na Etapa 2.1 pelo rasgo, encaixe a chave `KCD11` na sub-placa e vista-a com o **capuz de silicone estanque IP67** (passe uma linha finíssima de silicone neutro na saia do capuz para selar contra a sub-placa).
4. Lixe levemente a tinta vermelha em volta do furo `27 × 25 mm`, limpe com álcool isopropílico e **cole a sub-placa definitivamente por cima do convés com resina epóxi**.
5. **Teste rápido:** Ligue e desligue a chave pelo capuz de silicone e confira que o LED de energia do Arduino acende e apaga totalmente.

---

## Etapa 4 — Injeção Retrógrada de Graxa no Tubo do Leme (Popa — Parte 4.3)

> [!WARNING]
> **Por que fazer esta etapa EXATAMENTE agora?**
> 1. A escotilha de estibordo ainda está **aberta**, permitindo que o ar preso no tubo da madre do leme escape pela frente sem formar bolhas de pressão.
> 2. A biruta externa da proa ainda **não foi instalada**, permitindo virar o barco de cabeça para baixo sem risco de entortar a agulha!
> **NUNCA use vaselina farmacêutica pura:** ela derrete entre `37 °C` e `48 °C` sob o sol no convés vermelho e escorre para fora pela folga do eixo.

1. Encha uma seringa de **`1–3 mL`** com **Graxa de Silicone Dielétrica `NLGI #2`** (ou **Graxa Náutica com `PTFE`**), eliminando bolhas de ar.
2. Encaixe na seringa uma **cânula plástica flexível de cateter intravenoso `20G` ou `22G`** (descarte a agulha de aço!) ou uma ponteira plástica esticada a quente até `~0,9 mm`.
3. Com o casco **virado de cabeça para baixo** (apoiado em espuma/pano) e a tampa de estibordo **aberta**:
   - Introduza a ponta plástica `1,5 a 2,0 cm` dentro da folga inferior entre o eixo do leme e o tubinho.
   - Ligue o barco e o App v4.0 e vá movimentando o slider do **leme de bombordo a estibordo** continuamente enquanto injeta lentamente **`0,3 a 0,6 mL`** de graxa e recua a cânula devagar (isso distribui a graxa em 360° sem bolsas de ar).
4. Limpe o excesso externo e deslize um **micro anel de silicone (`DI ~1,5 mm`, `2 mm` de largura)** ou micro O-ring no eixo do leme encostado na saída inferior do tubo, com uma gotinha de graxa entre eles (atua como anel raspador anti-lavagem).

---

## Etapa 5 — Escotilha IP68 100% Externa de Estibordo (`58 × 28 mm` — Parte 4.1)

Toda a moldura é montada **na bancada, fora do barco**, e colada **100% por cima do convés** (sem precisar colocar mãos ou porcas por baixo da madeira).

```mermaid
flowchart LR
    M["1. Moldura Assimétrica<br/>70 × 42 mm (Janela 58 × 28 mm)<br/>Estibordo 5mm | Interna 9mm"] --> P["2. 2× Prisioneiros M2.5×10<br/>invertidos na aba larga (9mm)"]
    P --> L["3. Aba-Gaveta em 'L'<br/>na borda estreita (5mm)<br/>Fenda 3 × 3 mm"]
    L --> G["4. Gaxeta Silicone Moldada<br/>com Filme PVC (cura 24h)"]
    G --> T["5. Tampa 66 × 39 mm (2mm)<br/>+ Respiro ePTFE (furo 3-4mm)<br/>+ 2 Porcas Manuais M2.5"]
```

1. **Moldura Base ("Colarinho" Assimétrico em Policarbonato/Acrílico/PVC `2–3 mm`):**
   - Corte um retângulo externo de **`70 × 42 mm`** e recorte no meio a janela interna de **`58 × 28 mm`** deixando as abas assimétricas:
     - **`5,0 mm`** na borda externa de estibordo (cabe antes da quina do costado);
     - **`9,0 mm`** na borda interna (lado do mastro);
     - **`5,5 mm`** na borda de proa e **`6,0 mm`** na borda de popa.
2. **2 Prisioneiros Invertidos na Aba Larga (`9,0 mm`) — na bancada:**
   - Faça `2` furos de `2,5 mm` na aba larga de `9,0 mm`, espaçados `~36 mm` entre si, com leve escareado por baixo.
   - Passe **`2` parafusos inox `M2.5 × 10 mm` cabeça chata** de baixo para cima e trave as cabeças rentes à face inferior com cianoacrilato/epóxi para a base ficar 100% plana e as roscas apontarem para cima.
3. **Aba-Gaveta em "L" na Borda Estreita (`5,0 mm`) — na bancada:**
   - Ao longo dos `70 mm` da borda estreita de estibordo, cole uma **tira espaçadora** (`70 × 2,0 mm`, altura `~3,0 mm`) e, por cima dela, uma **aba retentora superior** (`70 × 5,0 mm`, espessura `2,0 mm`). Isso cria um encaixe tipo "gaveta" (`3,0 × 3,0 mm`) travando justamente o lado que mergulha primeiro aos `24,0°` de adernamento.
4. **Gaxeta de Silicone Moldada na Bancada:**
   - Aplique um cordão contínuo (`~2,0 mm` de espessura) de silicone neutro/acético sobre a face superior da moldura contornando a janela `58 × 28 mm` (por dentro da linha dos 2 prisioneiros).
   - Estique **filme plástico PVC de cozinha** por cima e encoste levemente a tampa plana para nivelar o cordão até curar (**24 horas**), removendo o filme depois — você terá uma junta plana perfeita sob medida.
5. **Tampa Transparente (`66 × 39 mm`, Policarbonato/Acrílico `2 mm`) + Respiro `ePTFE`:**
   - Faça `2` furos folgados (`3,0–3,2 mm`) alinhados aos prisioneiros (para a tampa entrar inclinada a `~15°` dentro da aba em "L" de estibordo e assentar sobre os prisioneiros).
   - Em área livre da tampa, faça `1` furo de **`3,0–4,0 mm`** e cole **por baixo** um disco de **membrana adesiva hidrofóbica `ePTFE`**. Isso equaliza os `±10,2 kPa` de dilatação/vácuo térmico solar sem deixar entrar uma gota de água!
6. **Colagem Única da Moldura no Convés:**
   - Antes de colar, deixe o cabo de carga **`JST-XH`** da LiPo preso em clipe/velcro acessível logo abaixo da janela `58 × 28 mm`.
   - Lixe levemente a tinta em volta do furo `58 × 28 mm`, limpe com álcool isopropílico e cole a face inferior plana da moldura **diretamente por cima do convés** com epóxi ou selante estrutural híbrido/silicone neutro.
   - Feche encaixando a borda de estibordo na aba em "L" e apertando à mão as **2 porcas borboleta/recartilhadas `M2.5`** com arruela de borracha/silicone.
   - > [!CAUTION]
     > **Regra de segurança:** Sempre **abra esta tampa** ao carregar a LiPo 2S pelo conector `JST-XH`.

---

## Etapa 6 — Construção e Balanceamento da Micro-Biruta Externa na Proa (Opção 3)

Com o barco já apoiado em pé no berço e o convés fechado:

1. **Base da Agulha (sem furar a madeira):**
   - Sobre a marcação exata do centro do `AS5600` (feita na Etapa 2.3 em `x ≈ 2,5 cm` da proa), cole um disquinho fino de PVC/acrílico (`Ø 12 mm × 1,5 mm`) com um pino/agulha de aço inox vertical no centro (`Ø 0,6–0,8 mm`, `~18 mm` de altura útil), travado com gotinha de epóxi na base.
2. **Rotor Leve da Biruta (`< 2,5 g`):**
   - Corte `~16 mm` de **tubinho capilar plástico/PTFE** e sele o topo com uma micro-gotinha de epóxi/cola quente (para que a ponta da agulha apoie por dentro do teto do tubinho como um pivô de atrito mínimo).
   - Na base do tubinho, cole um disquinho plástico leve com o **ímã diametral (`6 × 2 mm` ou `8 × 2 mm`)** centralizado de modo que, ao encaixar o rotor na agulha, o ímã gire livremente **`0,5 a 1,0 mm` acima do disco da base** (sem raspar).
   - Cole uma **haste traseira fina** (fibra/bambu fino ou palito fino `~45 mm`) com uma **aleta vertical de `Tyvek®`** (`~35 × 18 mm`) na ponta traseira.
3. **Regra Crítica do Contrapeso Dianteiro (Imune a 25° de Adernamento):**
   - Cole uma micro-haste dianteira (`~15 mm` à frente do pivô) com um **contrapeso** (pedacinho de fio de solda enrolado) e vá ajustando até o conjunto **equilibrar perfeitamente na horizontal** na ponta da agulha.
   - **Teste na mão:** Incline a proa do barco `35°` para a esquerda e `35°` para a direita. A biruta **não pode girar para baixo** por gravidade — se girar, ajuste milimetricamente o contrapeso dianteiro até ficar neutra!

---

## Etapa 7 — Calibração Completa no App v4.0 & Teste Final de Imersão

Ligue o barco, conecte o USB OTG no celular e abra **`🧭 CALIBRAR`**:

1. **Nivelar IMU (`0°`):** Apoie o barco bem nivelado em linha d'água (com a quilha em berço ou dentro de um balde/tanque calmo) e toque em **`Nivelar IMU (0°)`**.
2. **Zerar Biruta (`Proa`):** Aponte manualmente a cauda da biruta alinhada para trás (simulando vento exatamente de proa, `0°`) e toque em **`Zerar Biruta (Proa)`**.
3. **Conferir Sentidos dos Eixos (Teste Visual no Cockpit):**
   - Incline o barco para a **direita (estibordo)** → o clinômetro deve ir para `+` (direita). Se for para o lado oposto, marque **`Inv Roll`**.
   - Gire o barco no sentido **horário** visto de cima → o rumo `HDG` deve aumentar (`0° → 90° → 180°`). Se diminuir, marque **`Inv Giro`**.
   - Aponte o vento/biruta vindo de **estibordo** → `AWA` deve ser positivo (`+45°`, `+90°`). Se aparecer negativo, marque **`Inv Biruta`**.
   - Ative `🧭 RUMO` na mesa e gire o casco para a direita → o leme deve virar para a **esquerda** (bombordo) tentando corrigir a proa de volta. Se virar para o mesmo lado, marque **`Inv Leme`**.
   - Clique em **`SALVAR CONFIGURAÇÕES NO BARCO`** (grava na `EEPROM`).
4. **Calibrar Bússola 360° (Hard/Soft-Iron):**
   - Toque em **`Iniciar Bússola 360°`** (a pílula `MAG` fica âmbar), faça movimentos suaves girando o casco em **todas as direções e inclinações (movimento em "8" no ar)** por ~12 segundos longe de ferros/imãs externos e toque em **`Salvar Bússola 360°`**.
5. **Cancelar Interferência Harmônica do Ímã da Biruta:**
   - Com o **barco imóvel** na mesa, toque em **`Iniciar Harmônica Biruta 360°`**, gire **apenas a biruta com o dedo** em 2 ou 3 voltas completas devagar e toque em **`Salvar Harmônica Biruta`**. *(Mesmo com `AS5600` e `QMC5883L` afastados na proa, isso remove qualquer resíduo magnético da biruta sobre a bússola).*
6. **Teste Obrigatório de Imersão Estática (Auditoria Parte 7):**
   - Antes de ir ao lago, coloque o barco numa banheira ou tanque fundo e **force o adernamento lateral para `30°` durante `2 minutos`** (submergindo propositalmente a borda de estibordo/bombordo), além de borrifar água na proa/biruta.
   - Abra a escotilha de estibordo e confirme **interior 100% seco** antes da primeira velejada autônoma!
