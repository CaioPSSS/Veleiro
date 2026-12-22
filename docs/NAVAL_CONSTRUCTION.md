# Documentação de Construção Naval - Micro-Veleiro RC (38cm)

Este documento detalha a construção física do micro-veleiro RC de 38 cm, abrangendo as especificações reais auditadas do casco, física de micro-escala, mastreação, rigging, velas, ferragens e estratégias de estanqueidade.

---

## 1. Ficha Técnica Real do Casco (Auditada & Validada em Água)

| Parâmetro | Especificação Real Auditada |
| :--- | :--- |
| **LOA (Comprimento Total)** | 38,0 cm |
| **LWL (Linha d'Água)** | ~36,5 cm |
| **Boca Máxima ($B_{\max}$)** | ~10,2 cm |
| **Altura do Mastro** | 55,0 cm (acima do convés) |
| **Aspect Ratio (Mastreação/Casco)** | ~1.44 |
| **Deslocamento Calibrado em Água** | ~710 g (validado com ~2,0 cm de borda livre) |
| **Calado do Casco / Total** | $T_c \approx 3,90\text{ cm}$ / $T_{\text{total}} \approx 21,5\text{ cm}$ |
| **Altura Metacêntrica ($GM$)** | ~6,74 cm ($CG$ ~4,25 cm abaixo da linha do quilha-rabbet / ~10,15 cm abaixo do convés) |
| **Ângulo de Imersão da Borda** | ~21,4° na quina do convés; ~24,0° na escotilha de estibordo |
| **Casco** | Madeira/balsa reforçada, revestido com resina epóxi, pintura vermelha no convés superior |
| **Protetor de Proa (Bumper)** | Régua de plástico rígido termoformada, colada com epóxi |
| **Quilha** | Barbatana de policarbonato/acrílico rígido e translúcido (~14,8 cm × 2,5 cm) |
| **Lastro (Bulbo Atual)** | ~24 porcas sextavadas de aço (~M10) encapsuladas em resina epóxi (~303–310 g, $\rho_{\text{eff}} \approx 5,1\text{ g/cm}^3$) |

---

## 2. Física de Micro-Escala

O comportamento dinâmico de veleiros nesta escala é drasticamente diferente de embarcações maiores devido às propriedades dos fluidos em pequenas dimensões:

- **Regime de Baixo Número de Reynolds ($Re < 50.000$):** O ar atua como um fluido altamente viscoso na superfície das velas, resultando em estol laminar prematuro (separação precoce da camada limite).
- **Tensão Superficial:** A tensão superficial da água é um fator dominante, gerando um arrasto viscoso proporcionalmente muito maior do que em modelos maiores.
- **Velocidade Crítica de Casco ($F_n = 0,40$):** ~0,76 m/s (~1,47 nós / ~2,7 km/h).
- **Equilíbrio Lateral ($CE$ vs. $CLR$):** Com o mastro na posição real (~17,3 cm da proa) e quilha a ~20,5 cm, o centro vélico ($x_{\text{CE}} \approx 18,82\text{ cm}$) fica ligeiramente à vante do centro de resistência lateral ($x_{\text{CLR}} \approx 20,15\text{ cm}$), resultando em **Lead Estático de +3,64% do LWL** — tendência orçadora suave e segura em rajadas.
- **Filosofia de Design ("Race Car"):** O barco é projetado para ser rápido e manobrável. Devido à rigidez da mastreação e ao alto momento de adernamento, a vela mestra necessita de um *twist* (torção de 10° a 15° no topo) para aliviar rajadas.

---

## 3. Mastreação

A mastreação é o núcleo estrutural que suporta as cargas aerodinâmicas do veleiro.

- **Material:** Vareta sólida/tubular de fibra de vidro, seccionada de 1,0 m para 55,0 cm.
- **Método de Corte:** Envolvimento com fita crepe na área do corte, utilizando serra de dentes finos ou disco diamantado, seguido de chanfro com lixa d'água grão 600 para evitar deslaminação.
- **Mast Step (Base do Mastro Real):** Posicionado a **~17,3 cm a partir da extremidade da proa** (~45,6% do LOA), imediatamente à vante do berço do servo da vela.
- **Mast Rake (Inclinação do Mastro):** ~5° a 6° para a popa (deslocamento no topo), induzindo *weather helm* positivo de segurança.
- **Fixação de Ferragens:** Amarras navais com linha de multifilamento de pesca sobre o mastro previamente lixado. Proteção inicial com cola quente seguida de impregnação definitiva com resina epóxi.

### Tabela de Coordenadas do Mastro (Eixo Y a partir do Datum 0 no convés)

| Cota (cm) | Elemento |
| :--- | :--- |
| **55.0** | Topo - Antena Helical 433 MHz original do HC-12 soldada ao coaxial RG174 |
| **53.5** | Crane de Popa (Pivô do Backstay) |
| **52.0** | Head/Pena (Topo da Vela Mestra) |
| **50.0** | Forestay (Estai de Proa) + Jib Halyard (Adriça da Bujona) |
| **48.0** | Shrouds (Estais Laterais) |
| **36.2** | Argola Guia Intermediária 2 |
| **20.6** | Argola Guia Intermediária 1 |
| **5.0** | Tack/Amura da Mestra (Cunningham) |
| **4.5** | Gooseneck (Pivô da Retranca Mestra) |
| **0.0** | Convés (Datum) |

---

## 4. Sistema de Rigging

Todo o sistema de cabos e estais é projetado para máxima eficiência e mínimo arrasto.

- **Cabos:** Linha de pesca de multifilamento de 0,23 mm (baixo arrasto aerodinâmico, alta resistência à tração e alongamento zero).
- **Forestay (Estai de Proa):** Estrutural, fixado a 50 cm no mastro até o gancho de proa.
- **Jib Halyard (Adriça da Bujona):** Linha independente iniciada a 50 cm do mastro; suporta a pena da bujona e corre externamente ao longo da testa (*luff*) da vela.
- **Pivô da Bujona:** A base da retranca da bujona é conectada a um olhal no convés posicionado **atrás** do gancho do estai de proa, permitindo rotação livre em ambos os bordos sem interferência.
- **Shrouds (Estais Laterais):** Bilaterais, ancorados aos 48 cm do mastro, com fixação no convés ligeiramente atrás da linha de centro do mastro.
- **Backstay:** Vai da extremidade do crane (53,5 cm) até a popa. Controla a tensão geral do rigging e a curvatura (*bend*) do mastro.

---

## 5. Retrancas (Booms)

- **Material:** Varetas de bambu de alta densidade selecionadas, com diâmetro externo de ~4,0 mm.
- **Retranca da Mestra (Main Boom):** Comprimento físico 13,8 cm; esteira 12,5 cm (90%); margem traseira 1,3 cm para *outhaul*.
- **Retranca da Bujona (Jib Boom):** Comprimento físico 13,5 cm; esteira 11,5 cm (85%).
- **Reforço das Extremidades:** Amarras de multifilamento embebidas em cianoacrilato e resina epóxi.

---

## 6. Sistema de Silicone (Tensão Circunferencial / Hoop Stress)

- **Conceito:** Tubos de silicone (DI 3,0 mm) prensados sobre a vareta de bambu (DE 4,0 mm).
- **Física:** A deformação elástica circunferencial cria estresse de compressão contínuo (~370 gf de força de retenção estática para anel de 7 mm), mantendo regulagem firme sem derreter ao sol.
- **Montagem:** Anéis de 5 a 10 mm montados com álcool isopropílico como lubrificante volátil (3 anéis na mestra, 4 na bujona).

---

## 7. Velas (Material: Tyvek® Hard Structure Série 10)

### Preparação do Material
As folhas de Tyvek são submetidas a uma passagem a ferro com calor mínimo (utilizando papel manteiga para proteção contra fusão) e prensadas planas sob vidro pesado por 24 horas.

### Vela Mestra (Main Sail) - 470 mm × 125 mm (~335 cm²)
- **Testa (Luff):** Corte convexo de +10 mm, com ápice a 40% da altura (188 mm), criando camber estrutural de 8 a 10%.
- **Esteira (Foot):** 125 mm em corte reto. Base a 4,0 cm acima do convés.
- **Valuma (Leech):** Curva convexa de +10 a 15 mm (*roach*), estabilizada por 3 talas de filme PET rígido (2 mm × 40 mm).

### Vela da Bujona (Jib Sail) - 410 mm × 115 mm (~222 cm²)
- **Testa (Luff):** Corte côncavo de -2 mm (*luff hollow*) para compensar o *sag* do estai de proa.
- **Valuma (Leech):** Corte côncavo de -3 mm para manter tensão natural sem talas.
- **Esteira (Foot):** 115 mm em corte reto. Base a 3,0 cm acima do convés.

### Reforço e Acabamento
- Sanduíches triangulares de Tyvek de 3,5 cm nos olhais (*cringle*) e perfuração térmica com pino metálico aquecido (2 mm).

---

## 8. Ferragens de Convés

- **Bowsies (Esticadores):** Cartões de PVC rígido (8 mm × 4 mm, 3 furos de 0,8 mm) — 8 unidades.
- **Tubo em "U" / Chaminé para Passagem da Escota:** Barreira hidrostática elevada acima do nível do convés.

### Tabela de Aplicação de Nós

| Aplicação | Nó Recomendado | Razão da Escolha |
| :--- | :--- | :--- |
| **Olhais do Mastro** | Lais de Guia (Bowline) | Loop fixo de alta confiabilidade, não escorrega. |
| **Braço dos Servos** | Único/Clinch (Uni/Clinch) | Auto-blocante e eficaz em multifilamento liso. |
| **Outhaul na Retranca** | Nó Prusik (Prusik Hitch) | Desliza para ajuste sem carga e trava sob tração. |
| **Batente de Cabos** | Nó em Oito (Figure-Eight) | Impede retorno acidental para dentro dos tubos. |
| **Estais sem Bowsie** | Nó de Esticador (Taut-Line Hitch) | Atrito ajustável sem ferragem rígida. |

---

## 9. Estanqueidade do Convés & Termodinâmica do Casco Contínuo

Como o volume interno do casco é **contínuo** entre a popa e a proa e os 2 compartimentos traseiros foram permanentemente selados:
- **Pressurização Solar:** O aquecimento interno de 25 °C para 55 °C sob o sol gera **+10,2 kPa (+104 cm H₂O)** de sobrepressão (equivalente a ~1,69 kgf empurrando a escotilha de 58 × 28 mm para cima), seguida de vácuo equivalente ao esfriar na água fria.

### Pontos de Entrada e Soluções Definitivas (Bancada Artesanal)

1. **Compartimentos Traseiros (Popa):** Selados permanentemente com acetato/epóxi e reforço estrutural de bambu.
2. **Escotilha Dianteira de Estibordo (`58 × 28 mm`, acesso à bateria LiPo fixa para recarga JST-XH e USB):**
   - Por ficar a apenas ~6 mm da borda e submergir aos **24,0° de adernamento**, exige vedação IP68, mas sem precisar trabalhar por baixo da face interna do convés.
   - **Projeto (100% Externo — montado na bancada e colado por cima do convés):** Moldura base assimétrica (`70 × 42 mm`, janela `58 × 28 mm`; `5 mm` na borda de estibordo, `9 mm` na borda interna) com **aba-gaveta em "L"** colada na borda estreita de estibordo + **2 prisioneiros invertidos M2.5** na borda interna larga + **gaxeta de silicone moldada com filme PVC** + tampa transparente de policarbonato/acrílico 2 mm (`66 × 39 mm`) presa por **2 porcas manuais/borboleta M2.5 inox** + **membrana respirável hidrofóbica ePTFE** colada em furo de 3–4 mm na tampa para equalizar os ±10,2 kPa térmicos sem deixar entrar água.
   - *Nota de segurança:* Abrir sempre esta tampa durante o carregamento balanceado da LiPo 2S.
3. **Furo Menor de Bombordo (`27 × 25 mm`, Chave Liga/Desliga):**
   - Selar permanentemente com **sub-placa rígida** colada em epóxi contendo recorte padrão `19,2 × 13,0 mm` para chave gangorra KCD11 vestida com **capuz de silicone estanque IP67** (acionamento externo sem abrir o casco).
4. **Tubo da Madre do Leme (Popa já selada):**
   - **Não usar vaselina farmacêutica pura:** derrete entre 37 °C e 48 °C sob sol no convés escuro, escorre e rompe o selo.
   - **Solução definitiva:** Com a escotilha de estibordo aberta (escape de ar), injetar de forma retrógrada por baixo do casco **0,3 a 0,6 mL de Graxa de Silicone Dielétrica NLGI #2 ou Graxa Náutica com PTFE** (ponto de gota > 190 °C; tampão de 30 mm resiste a ~96 kPa / 9,8 m H₂O) usando seringa de 1–3 mL com cânula flexível plástica de cateter 20G/22G, girando o leme pelo app durante a injeção e instalando um micro anel O-ring / silicone na saída inferior do eixo como raspador.

---

## 10. Micro-Biruta Magnética Estanque "Sem Furo" (`AS5600`) na Proa

Para medir o **vento aparente real (`AWA`)** sem adicionar peso no topo do mastro (55 cm) nem perfurar o convés de balsa:

1. **Princípio Magnético Através do Convés (100% IP68):**
   - O sensor **AS5600** (encoder magnético Hall sem contato de 12 bits) é colado **por dentro do casco**, na face inferior do teto do convés na proa (`x ≈ 2,5 cm` à vante do gancho do estai de proa, e a **≥ 15 cm de distância** do magnetômetro `QMC5883L` ou compensado via calibração harmônica de 360° no App).
   - O campo magnético de um pequeno ímã diametral de neodímio atravessa os `~2 mm` de madeira balsa + epóxi sem perda angular mensurável, permitindo leitura contínua de `0..360°` com **zero furos no convés**.
2. **Montagem Mecânica Externa (Pórtico Não-Magnético de Duplo Mancal — Zero Aço Ferromagnético):**
   - **Proibido usar agulhas de costura ou rolamentos comuns de aço:** Agulhas de costura (mesmo "inox" `AISI 420`) são ferromagnéticas, atraindo lateralmente o ímã de neodímio e travando a rotação.
   - **Pórtico em `"Π"` + Eixo Não-Magnético Cativo:** Um pequeno pórtico de policarbonato/PVC `2,0 mm` (`18 × 10 × 18 mm`, colado apenas pelos dois pés laterais deixando o centro `Ø 10 mm` livre sobre o convés) guia um **eixo vertical 100% não-magnético (`Ø 1,4–1,5 mm` de cobre rígido `1,5 mm²`, latão ou fibra de vidro)** através de dois furos coaxiais de `Ø 1,8 mm`, apoiado axialmente em uma **micro-miçanga redonda de vidro polido (`Ø 3,0 mm`)** (ou anel `PTFE`).
   - **Ímã Diametral Maciço (`Ø 6,0 × 2,5 mm`, sem furo):** Colado **inteiro de topo** na extremidade inferior do eixo giratório (nada atravessa o ímã!), suspenso a `~0,6 mm` acima do convés liso (`~2,6 mm` totais até o chip `AS5600` interno, dentro da faixa ótima `0,5–3,0 mm`). Veja as **Pranchas 07/08 e 08/08** em [GUIA_DE_MONTAGEM.md](GUIA_DE_MONTAGEM.md).
   - **Regra Crítica do Contrapeso Dianteiro (Equilíbrio no Eixo):** Balanceie a haste da biruta com um micro-contrapeso de estanho na ponta dianteira (`15 mm` à frente do eixo contra `45 mm` da aleta traseira de `Tyvek®`) até que o `CG` caia exatamente no eixo vertical — tornando a leitura imune a `25°–35°` de adernamento.
