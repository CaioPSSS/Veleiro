# Relatório Final de Auditoria Técnica — Micro-Veleiro RC (38 cm)

> [!NOTE]
> Este relatório consolida a inspeção forense das 11 fotografias reais (`IMG_6250` a `IMG_6260`), o recálculo estrutural e hidrostático calibrado pelo teste real de flutuação (~2,0 cm de borda livre), as simulações de aerodinâmica/VPP, termodinâmica de casco selado e link RF 433 MHz, bem como as melhorias implementadas e compiladas no **Firmware v15.0**, **App Android v3.0** e **documentação do repositório**.

---

## 1. Visão Executiva, Filosofia do Projeto & Matriz de Divergências

O **Veleiro RC** segue uma filosofia de micro-regata (*pocket race car* em $LOA = 38,0\text{ cm}$ e mastreação de $55,0\text{ cm}$, razão rig/casco $\approx 1,44$) projetado para operar sob **baixo número de Reynolds** ($Re \approx 5.800\text{ a }43.700$) com alta agilidade de governo e tolerância a rajadas via *twist* na valuma.

A inspeção cruzada entre as fotos do protótipo construído e os arquivos anteriores do repositório revelou **7 divergências relevantes** entre o estado físico real e o que estava documentado/assumido:

| Aspecto | O que a Doc / Código Anterior Assumia | Estado Real Auditado (Fotos + Entrevista) | Impacto de Engenharia |
| :--- | :--- | :--- | :--- |
| **Lastro do Bulbo** | Pesos de chumbo perfilados | **~24 porcas sextavadas de aço (~M10)** encapsuladas em resina ($\sim 303\text{–}310\text{ g}$, $\rho_{\text{eff}} \approx 5,1\text{ g/cm}^3$) | Desloca ~61 cm³ na ponta da quilha vs. ~27–35 cm³ do chumbo (empuxo perdido), mas validado em água com 2,0 cm de borda livre |
| **Posição do Mastro** | 12,5 a 13,5 cm da proa (rake 2–3°) | **~17,3 cm da proa** (~45,6% do LOA), rake ~5°–6° | Excelente para o casco real: coloca o **Lead Estático em +3,64%** do LWL |
| **Bateria & Acesso** | Troca genérica / 8,0 V cold-start | **LiPo 2S RC padrão fixa lá dentro**, recarga puxando cabo `JST-XH` pelo furo de estibordo | Exige abertura frequente da tampa de estibordo e corte total do `+Bateria` **antes** do divisor `100k/10k` |
| **Volume Interno** | Compartimentos independentes | **Casco internamente contínuo** (popa selada comunica com a proa) | Sol aquece o ar interno (+10,2 kPa) e o resfriamento na água gera vácuo (-10,2 kPa) que força a graxa do leme |
| **Lubrificante do Leme** | Vaselina sólida ou graxa de lítio | Risco crítico se usar **vaselina pura** (derrete a 37–48 °C sob sol no convés vermelho) | Substituída por **Graxa de Silicone NLGI #2** ou **Graxa Náutica com PTFE** injetada por baixo |
| **Antena no Mastro** | Coaxial + ponta estendida | Mola helicoidal original 433 MHz no topo do `RG174` (55 cm) | Boa margem RF (+37,1 dB a 100 m); ganha +3 dB extras adicionando fio radial (*counterpoise*) de 16,4 cm |
| **Link USB/RF** | Status verde só por USB OTG; envio sem throttle | Arrasto de slider enviava a 60–120 Hz (~95% colisão RF) + cegueira de queda de RF + risco de bootloop no WDT | **Corrigido no Firmware v15.0 e App v3.0** |

### Evidências Fotográficas de Inspeção Estrutural

| Convés Dianteiro (2 Furos Abertos) | Popa Selada (2 Compartimentos Traseiros) |
| :---: | :---: |
| ![Convés dianteiro com os dois furos abertos e base do mastro](images/audit_front_deck.jpg) | ![Convés e compartimentos traseiros selados com acetato e bambu](images/audit_stern_deck.jpg) |

| Bulbo de Porcas M10 Encapsulado em Resina | Topo do Mastro (Mola Helicoidal 433 MHz + Crane) |
| :---: | :---: |
| ![Vista inferior do bulbo com porcas sextavadas encapsuladas em resina](images/audit_bulb.jpg) | ![Topo do mastro com mola helicoidal 433 MHz e crane](images/audit_masthead.jpg) |

---

## 2. Fotogrametria Calibrada, Hidrostática & Simulação VPP

### 2.1 Balanço de Massas Calibrado pelo Teste em Água
Como o veleiro flutuou bem nivelado com **~2,0 cm de borda livre** na meia-nau com tudo embarcado e LiPo 2S RC padrão, o modelo hidrostático calibrado converge para uma **massa total real de ~710 g**:

| Subsistema | Massa Estimada | Cota Vertical (Rel. ao Rabbet da Quilha) | Observação |
| :--- | :---: | :---: | :--- |
| Casco balsa + epóxi + pintura + popa selada | ~182 g | +3,8 cm | Inclui reforços de bambu e dome do servo |
| Bulbo (porcas M10 + encapsulamento epóxi) | ~303 g | -16,2 cm | Densidade composta $\rho_{\text{eff}} \approx 5,1\text{ g/cm}^3$ |
| Servo da vela (`MG996R`) + servo do leme | ~67 g | +3,6 a +4,2 cm | Metal gear na escota; micro servo no leme |
| Bateria LiPo 2S RC padrão | ~58 g | +2,2 cm | Fixada baixa na proa/meia-nau |
| Eletrônica (Nano + 2 Bucks + HC-12 + chave/fios) | ~42 g | +3,5 cm | Alojada no compartimento dianteiro |
| Mastreação + retrancas + velas Tyvek + coax | ~34 g | +30,9 cm | Cota média acima do rabbet |
| Barbatana da quilha + pá do leme | ~24 g | -7,4 a -4,0 cm | Policarbonato/acrílico + leme vermelho |
| **Total Calibrado** | **~710 g** | **$KG = -4,25\text{ cm}$** | **10,15 cm abaixo do convés** |

### 2.2 Parâmetros Hidrostáticos & Ângulos Críticos de Imersão
- **Calado do casco ($T_c$):** `3,90 cm` | **Calado total (com bulbo):** `21,5 cm` | **Borda livre:** `2,00 cm` | **Boca na linha d'água ($B_{WL}$):** `9,77 cm`
- **Estabilidade inicial:** $KB = +0,65\text{ cm}$, $BM = +1,84\text{ cm}$, $KG = -4,25\text{ cm}$ $\implies$ **$GM = 6,74\text{ cm}$** (muito estável para um micro-veleiro de 38 cm).
- **Ângulos de imersão lateral (física de casco em V-chine):**
  - Borda do convés a meia-nau ($y = 5,1\text{ cm}$): **submerge aos 21,4° de adernamento**.
  - Borda externa da escotilha de estibordo ($y = 4,5\text{ cm}$, a ~6 mm da quina): **submerge aos 24,0°**.
  - Borda externa do furo da chave em bombordo ($y = 4,4\text{ cm}$): **submerge aos 24,4°**.

> [!IMPORTANT]
> Como o convés imerge já em **21,4°–24,0°** (o que ocorre em rajadas moderadas de ~9 nós), as duas aberturas dianteiras **trabalham submersas** durante a orça com vento. Fita isolante ou tampas apenas encaixadas não bastam — é obrigatória vedação contínua de grau **IP67/IP68**.

### 2.3 Equilíbrio Vélico-Hidrodinâmico ($CE$ vs. $CLR$) e VPP
- **Área vélica total:** $557\text{ cm}^2$ ($335\text{ cm}^2$ mestra + $222\text{ cm}^2$ bujona) | $z_{CE} \approx 20,4\text{ cm}$ acima do convés.
- **Centro Vélico real (mastro a 17,3 cm da proa):** $x_{CE} = 18,82\text{ cm}$ da proa.
- **Centro de Resistência Lateral (casco + quilha a 20,5 cm + bulbo, sem leme):** $x_{CLR} = 20,15\text{ cm}$ da proa.
- **Lead Estático Real:** $(20,15 - 18,82) / 36,5 = \mathbf{+3,64\%}$ do LWL (faixa clássica ideal para micro-veleiros RC: $+3\%$ a $+8\%$).
- **Velocidade crítica de casco ($F_n = 0,40$, $LWL = 36,5\text{ cm}$):** **$0,76\text{ m/s}$ ($1,47\text{ nós}$ / $2,7\text{ km/h}$)**.

| Vento Local (altura da vela) | Equiv. Meteorológico (10 m) | $Re$ (corda média) | Força na Vela | Tensão Escota (est.) | Adernamento s/ *Twist* | Adernamento c/ *Twist* (Atual) | Adernamento c/ Upgrade Chumbo (+50 g) |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **4 nós** (2,1 m/s) | 6,1 nós | ~11.700 | ~15 gf | ~13 gf | 6,6° | **4,9°** | 3,7° |
| **6 nós** (3,1 m/s) | 9,1 nós | ~17.500 | ~35 gf | ~30 gf | 14,5° | **10,7°** | 8,3° |
| **8 nós** (4,1 m/s) | 12,1 nós | ~23.300 | ~62 gf | ~53 gf | 24,3° | **18,5°** | 14,4° |
| **10 nós** (5,1 m/s) | 15,2 nós | ~29.200 | ~97 gf | ~82 gf | 35,1° | **27,2°** | 21,7° |
| **12 nós** (6,2 m/s) | 18,2 nós | ~35.000 | ~139 gf | ~118 gf | 45,6° | **36,6°** | 29,4° |
| **15 nós** (7,7 m/s) | 22,7 nós | ~43.700 | ~218 gf | ~185 gf | 57,0° | **49,2°** | 41,4° |

*Conclusão VPP:* O *twist* de 10°–15° no topo da mestra reduz o adernamento em ~7°–9° em vento forte, mantendo a escotilha fora da água até ~9 nós de vento real na superfície. Um upgrade futuro para bulbo de chumbo puro perfilado (~360 g, volume apenas 35,3 cm³) elevaria o momento restaurador em **+38%** (de 0,234 N·m para 0,307 N·m a 30°).

---

## 3. Recálculo Estrutural & Mecânico

![Perfil lateral do casco, quilha e leme](images/audit_hull_profile.jpg)

| Elemento | Carga Simulada | Resultado Calculado | Margem / Veredito |
| :--- | :--- | :--- | :--- |
| **Barbatana da Quilha** ($L=148\text{ mm}$, $c=25\text{ mm}$) | Flexão lateral 1G (barco de lado) e choque 3G (transporte/onda) | Se $t=3\text{ mm}$: $\sigma_{1G}=13,1\text{ MPa}$, $\sigma_{3G}=39,4\text{ MPa}$, flecha $19,5\text{ mm}$. Se $t=4\text{ mm}$: $\sigma_{1G}=7,4\text{ MPa}$, $\sigma_{3G}=22,2\text{ MPa}$, flecha $8,2\text{ mm}$ | **Atenção:** Se for policarbonato, é dúctil (~65 MPa) e seguro; se for acrílico comum, micro-trincas na raiz reduzem fadiga para ~15 MPa — **nunca apoie o barco de lado pelo bulbo fora d'água** |
| **Mastro Fibra de Vidro** ($L_{\text{livre}}=480\text{ mm}$) | Compressão vertical dos estais (flambagem de Euler) | $d=4\text{ mm} \implies P_{cr} = 20,5\text{ N}$ ($2,09\text{ kgf}$); $d=5\text{ mm} \implies 49,9\text{ N}$ ($5,09\text{ kgf}$) | Seguro para tensão manual de rigging (~0,6–1,2 kgf total) |
| **Anéis de Silicone nas Retrancas** (DI 3 mm em DE 4 mm, larg. 7 mm) | *Hoop stress* circunferencial | Pressão radial $0,33\text{ MPa}$, força de atrito estático **~3,6 N (~370 gf)** | Superior à tensão máxima de escota (~185 gf a 15 nós) com folga de ~2× |
| **Eixo & Servo do Leme** ($V=1,0\text{ m/s}$, $\delta=35^\circ$) | Pressão hidrodinâmica em leme não-compensado | Força lateral $134\text{ gf}$, torque no eixo **$98\text{ gf}\cdot\text{cm}$ ($0,10\text{ kgf}\cdot\text{cm}$)** | Fator de segurança **~18×** para micro servo (1,8 kgf·cm) |

---

## 4. Termodinâmica do Casco & Projetos Mecânicos Artesanais (Sem Impressora 3D)

Como o interior do casco é **contínuo** entre a popa selada e a proa:
- **Física Térmica:** Aquecer o ar aprisionado de $25\ ^\circ\text{C}$ (sombra) para $55\ ^\circ\text{C}$ (sol sobre convés vermelho escuro) gera **$\Delta P = +10.201\text{ Pa}$ ($+104\text{ cm H}_2\text{O}$)** — **30× maior** que a pressão hidrostática da água na popa ($343\text{ Pa}$). Sobre a tampa de estibordo ($58 \times 28\text{ mm}$), isso aplica **$16,6\text{ N}$ ($\sim 1,69\text{ kgf}$)** empurrando a tampa para cima!
- **Por que ímãs pequenos falhariam:** Comprimir uma gaxeta macia de silicone (perímetro $188\text{ mm}$, $30\%$ de deformação) exige **~127 N (~13,0 kgf)** de aperto total. Quatro ímãs pequenos (4×2 mm) entregariam apenas ~1,8 kgf, cedendo à pressão solar e vazando aos 24° de adernamento. Como trabalhar por baixo da face interna do convés é inviável com o casco já montado, a solução definitiva é montar na bancada uma **moldura externa ("colarinho") colada 100% POR CIMA do convés**, usando uma **aba-gaveta em "L"** como trava contínua na borda estreita de estibordo + **2 prisioneiros invertidos M2.5** no lado interno largo.

```mermaid
flowchart LR
    subgraph Estibordo ["Furo Estibordo (58x28mm) - Montagem 100% Externa por Cima"]
        CF["Moldura Base 70x42mm<br/>(Colada por cima do convés)"] --> PN["Borda Estreita (5mm): Aba-Gaveta em L<br/>Borda Larga (9mm): 2x Prisioneiros M2.5"]
        PN --> GX["Gaxeta de Silicone Neutro<br/>moldada na bancada (Filme PVC)"]
        GX --> TP["Tampa Transparente 2mm (66x39mm)<br/>+ 2x Porcas Manuais + Respiro ePTFE"]
    end
    subgraph Bombordo ["Furo Bombordo (27x25mm) - Chave Geral"]
        SP["Sub-placa PVC/Acrílico<br/>colada com Epóxi (rasgo 19.2x13mm)"] --> SW["Chave KCD11 + Capuz Silicone IP67<br/>Corta +Bateria ANTES do divisor"]
    end
```

### 4.1 Furo Dianteiro de Estibordo (`58 × 28 mm`) — Escotilha IP68 100% Externa ("Aba-Gaveta em L + 2 Prisioneiros")

Tudo é montado **fora do barco, na bancada**, e depois colado **por cima** da face externa do convés (zero necessidade de colocar a mão ou porcas por baixo do convés):

1. **Moldura Base ("Colarinho" Assimétrico em Policarbonato/Acrílico/PVC 2–3 mm):**
   - Recorte externo de **`70 × 42 mm`** e janela interna de **`58 × 28 mm`** (alinhada exatamente ao furo atual do convés, sem perder espaço para puxar o cabo `JST-XH` ou plugar USB no Nano).
   - Distribua as abas assimetricamente conforme o espaço real do convés: **`5,0 mm`** na borda externa de estibordo (cabe antes da quina do costado), **`5,5 mm`** na proa, **`6,0 mm`** na popa e **`9,0 mm`** na borda interna (lado do mastro).
2. **2 Prisioneiros Invertidos na Borda Larga (`9,0 mm`) — na bancada:**
   - Faça 2 furos de `2,5 mm` na aba interna larga (`9,0 mm`), espaçados ~36 mm entre si, com leve escareado na face inferior.
   - Passe **2 parafusos inox M2.5 × 10 mm de cabeça chata de baixo para cima**, travando as cabeças rente à face inferior com cianoacrilato/epóxi para que a base permaneça plana e os 2 pinos roscados apontem para cima.
3. **Aba-Gaveta em "L" na Borda Estreita (`5,0 mm`) — na bancada:**
   - Ao longo dos `70 mm` da borda estreita de estibordo, cole sobre a moldura uma **tira espaçadora** (`70 × 2,0 mm`, altura `~3,0 mm`) e, por cima dela, uma **aba retentora superior** (`70 × 5,0 mm`, espessura `2,0 mm`). Isso forma uma fenda horizontal ("gaveta") de `3,0 mm` de profundidade × `3,0 mm` de altura ao longo de toda a borda que mergulha primeiro aos 24,0°.
4. **Gaxeta de silicone moldada na bancada:**
   - Aplique um cordão contínuo (~2,0 mm) de **silicone neutro/acético** na face superior da moldura contornando a janela `58 × 28 mm` (por dentro da linha dos 2 prisioneiros).
   - Cubra com **filme plástico PVC de cozinha** bem esticado e encoste levemente a tampa transparente para nivelar até curar (24 h), obtendo uma junta plana sob medida.
5. **Tampa Transparente (`66 × 39 mm`, Policarbonato/Acrílico 2 mm) + Respiro ePTFE:**
   - Faça 2 furos folgados (`3,0–3,2 mm`) para a tampa entrar inclinada (~15°) dentro da aba em "L" de estibordo e assentar sobre os 2 prisioneiros M2.5.
   - Fure a tampa com broca de **3,0–4,0 mm** em área livre e cole por baixo um disco de **membrana adesiva hidrofóbica ePTFE** (equaliza os $\pm 10,2\text{ kPa}$ térmicos sem entrar água).
6. **Colagem Única por Cima do Convés & Fechamento sem Ferramentas:**
   - Lixe levemente o contorno superior da tinta vermelha ao redor do furo `58 × 28 mm`, limpe com álcool isopropílico e cole a face inferior plana da moldura **diretamente por cima do convés** com epóxi ou selante estrutural híbrido/silicone neutro.
   - Na beira d'água, encaixe a borda de estibordo da tampa na aba em "L" (que atua como fulcro contínuo comprimindo toda a borda externa) e aperte à mão **apenas 2 porcas recartilhadas ou borboleta M2.5 inox** com arruela de borracha/silicone nos prisioneiros internos — abre e fecha em segundos sem ferramentas!
   - **Sempre carregue a LiPo 2S com a tampa aberta**, mantendo o conector `JST-XH` acessível em um clipe/velcro interno.

### 4.2 Furo Dianteiro de Bombordo (`27 × 25 mm`) — Sub-Placa + Capuz IP67 + Corte Total
1. **Recorte da sub-placa:** Corte um retângulo de PVC rígido ou policarbonato de **~34 × 32 mm** e abra no centro o rasgo exato da chave gangorra KCD11 (**`19,2 × 13,0 mm`**).
2. **Capuz Estanque:** Vista a chave com um **capuz de silicone estanque para chave KCD11 (IP65/IP67)**, selando a sub-placa ao convés com epóxi.
3. **Correção Elétrica Obrigatória (Bateria Fixa):** Passe o polo `+` da bateria pela chave **ANTES** da entrada dos 2 Bucks **E ANTES** do resistor de 100kΩ do divisor de tensão. Se o divisor ficar ligado direto na bateria, consome ~73 µA contínuos (~53 mAh/mês) mesmo com a chave desligada.

### 4.3 Tubinho da Madre do Leme (Com os 2 Compartimentos Traseiros Já Selados)

![Vista da popa e entrada do tubo da madre do leme](images/audit_stern_rudder.jpg)

> [!WARNING]
> **Reprovada a vaselina farmacêutica pura:** Seu ponto de fusão é de **37 °C a 48 °C**. Sob sol em cima do convés vermelho escuro (45–55 °C), ela derrete, vira óleo fino e escorre para fora pela folga do leme, rompendo a vedação.

**Protocolo Passo a Passo de Injeção Retrógrada (sem abrir a popa):**
1. **Graxa correta:** Use **Graxa de Silicone Dielétrica NLGI #2** (>200 °C) ou **Graxa Náutica com PTFE** (>190 °C). Em 30 mm de tubo com folga radial de 0,25 mm, uma graxa NLGI #2 suporta **96.000 Pa (9,8 metros de coluna d'água)**.
2. **Abra a tampa dianteira de estibordo** antes de injetar para o ar deslocado escapar pela frente.
3. **Seringa + cânula plástica:** Encha uma seringa de 1–3 mL e encaixe uma **cânula plástica flexível de cateter intravenoso 20G/22G** (sem agulha metálica) ou ponteira plástica esticada a quente (~0,9 mm).
4. **Injeção com movimento:** Com o casco de cabeça para baixo, introduza a cânula ~1,5–2,0 cm pela folga inferior do eixo, injete **0,3 a 0,6 mL** recuando lentamente enquanto **gira o leme pelo App Android** para distribuir a graxa em 360° sem bolhas.
5. **Anel raspador externo:** Deslize um pequeno anel de silicone (DI ~1,5 mm) ou micro O-ring no eixo do leme encostado na saída inferior do tubo com uma gota de graxa entre eles.

---

## 5. Auditoria Eletroeletrônica, Bateria & Link RF 433 MHz

### 5.1 Orçamento de Link RF 433 MHz (*Two-Ray* sobre Água)
Operador a $h_t = 1,30\text{ m}$ na margem, mola helicoidal original do HC-12 no topo do mastro ($h_r = 0,58\text{ m}$), $+20\text{ dBm}$ e sensibilidade $-112\text{ dBm}$ (FU3 @ 9600 bps):

| Distância | Perda de Canal (*Two-Ray*) | RSSI Estimado (Config. Atual) | Margem de Link Atual | RSSI c/ Radial 16,4 cm no Mastro |
| :---: | :---: | :---: | :---: | :---: |
| **30 m** | 61,5 dB | -53,9 dBm | **+58,1 dB** | -50,9 dBm (**+61,1 dB**) |
| **50 m** | 70,4 dB | -62,8 dBm | **+49,2 dB** | -59,8 dBm (**+52,2 dB**) |
| **100 m** | 82,5 dB | -74,9 dBm | **+37,1 dB** | -71,9 dBm (**+40,1 dB**) |
| **150 m** | 89,5 dB | -81,9 dBm | **+30,1 dB** | -78,9 dBm (**+33,1 dB**) |
| **250 m** | 98,4 dB | -90,8 dBm | **+21,2 dB** | -87,8 dBm (**+24,2 dB**) |

- **Upgrade opcional barato:** Soldar um fio fino de **16,4 cm** na malha externa do `RG174` no topo do mastro, descendo rente ao mastro, forma um dipolo assimétrico completo e adiciona **+3 dB** estáveis.

### 5.2 Auditoria do Bastão Transmissor USB OTG (`IMG_6259`)

| Mola Helicoidal e Placa HC-12 TX | Conector USB e Jumpers Expostos |
| :---: | :---: |
| ![Detalhe do módulo HC-12 e mola helicoidal no bastão transmissor](images/audit_tx_top.jpg) | ![Detalhe do conector USB e jumpers no bastão transmissor](images/audit_tx_usb.jpg) |

Melhorias recomendadas na estação terrestre:
1. **Capacitor de reserva:** Soldar eletrolítico de **`100 µF a 470 µF` (10V+)** em paralelo com `VCC`/`GND` do HC-12 para absorver picos de ~100 mA no OTG.
2. **Proteção da mola helicoidal:** Endireitar a mola soldada em `ANT` e cobrir com termo-retrátil transparente ou cápsula plástica (sem metal).
3. **Eliminação de jumpers soltos e fita:** Substituir jumpers Dupont por fios soldados diretos imobilizados com termo-retrátil/cola quente.

### 5.3 Autonomia Estimada (LiPo 2S até Corte de 7,0 V)
- **500 mAh:** ~2,4 h (4 kt) | **~1,4 h** (8 kt) | ~0,7 h (13 kt)
- **850 mAh:** ~4,2 h (4 kt) | **~2,3 h** (8 kt) | ~1,1 h (13 kt)
- **1500 mAh:** ~7,3 h (4 kt) | **~4,1 h** (8 kt) | ~2,0 h (13 kt)

---

## 6. Melhorias Implementadas e Compiladas no Repositório

1. **Firmware Embarcado v15.0** — [Veleiro.ino](../ArduinoEmbarcado/Veleiro/Veleiro.ino) *(Compilado via `arduino-cli` para `arduino:avr:nano`: 7.506 bytes Flash / 24%, 570 bytes RAM / 27%)*:
   - Rotina `.init3` (`get_mcusr()`) impedindo bootloop infinito de WDT em Nanos *Old Bootloader*.
   - Pré-carregamento dos servos antes do `attach()` e centro simétrico exato em `byteLeme = 128`.
   - Amostrador de bateria corrigido (500 ms sem descarte) + `tensaoRefInterna` calibrável.
   - Telemetria half-duplex sincronizada (`+6 ms` quando flag `0x02` ativa) + `statusHex` estendido (bateria crítica/perigo, `WDT`, `Failsafe`, qualidade de uplink `0..15`).
2. **Aplicativo Android v3.0** — [MainActivity.kt](../ControleCelular/ControleVeleiro/app/src/main/java/com/example/controleveleiro/MainActivity.kt), [content_main.xml](../ControleCelular/ControleVeleiro/app/src/main/res/layout/content_main.xml), [ControleVeleiroV3.apk](../ControleCelular/ControleVeleiroV3.apk) *(Compilado via `./gradlew.bat assembleDebug`: `BUILD SUCCESSFUL`)*:
   - Rate-limiter de 20 Hz (`50 ms`) + polling sincronizado (`2,5 s` com guarda de `60 ms`).
   - Monitor real de Link RF (`USB OFF`, `USB OK • AGUARDANDO RF`, `LINK RF OK`, `SEM SINAL RF!` após 8 s).
   - Presets `ORÇA` (`235`), `TRAVÉS` (`135`), `POPA` (`15`), Auto-Centro chaveável, Trim digital (`±30`), Voz Náutica TTS (`pt-BR`) e `FLAG_KEEP_SCREEN_ON`.
3. **Documentação Técnica Atualizada:** [README.md](../README.md), [NAVAL_CONSTRUCTION.md](./NAVAL_CONSTRUCTION.md), [ELECTRONICS.md](./ELECTRONICS.md), [COMMUNICATION_PROTOCOL.md](./COMMUNICATION_PROTOCOL.md), [FIRMWARE_REFERENCE.md](./FIRMWARE_REFERENCE.md), [ANDROID_APP.md](./ANDROID_APP.md) e [TROUBLESHOOTING.md](./TROUBLESHOOTING.md).
