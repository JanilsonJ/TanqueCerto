# Domínio e dados

Tudo aqui é Kotlin puro, testado em JVM, sem `android.*`. É a etapa 1: corrige respostas erradas antes de mudar o visual.

## Modelo

```kotlin
enum class FuelType { ETHANOL, GASOLINE, DIESEL }

enum class Fuel(val type: FuelType) { ETHANOL, REGULAR, PREMIUM, DIESEL, DIESEL_S10 }   // DIESEL é o comum, S500

enum class EngineType(val fuelTypes: List<FuelType>) { FLEX, GASOLINE, DIESEL }   // fuels: os combustíveis, na ordem da tela

@JvmInline value class PricePerLiter(val thousandths: Int)   // 4,09 → 4090; 4,199 → 4199

data class PriceQuote(val regularPrice: PricePerLiter, val promoPrice: PricePerLiter? = null)

data class ScreenReading(val quotes: Map<Fuel, List<PriceQuote>>)   // vazio = nenhum preço útil

data class FuelPrices(val byFuel: Map<Fuel, PricePerLiter>)         // um preço por combustível, já escolhido
```

O leitor de tela descarta o GNV.

O preço em milésimos inteiros permite comparar e deduplicar sem erro de ponto flutuante. A divisão pelo consumo usa `Double`.

`FuelRecommendation(fuel: String, message: String)` **deixa de existir**. Hoje o serviço e os testes comparam textos como `"ETANOL COMPENSA"`. O resultado passa a ser um tipo, e cada tela escolhe as palavras:

```kotlin
sealed interface Comparison {
    data class Winner(val ranking: List<FuelCost>, val savingsPerTank: Double, val against: Fuel) : Comparison
    data class Tie(val ranking: List<FuelCost>, val differencePerTank: Double) : Comparison
    data class SingleFuel(val ranking: List<FuelCost>) : Comparison                    // motor de um tipo só
    data class Estimate(val likely: FuelType, val ratio: Double) : Comparison          // sem carro
    data class MissingPrice(val missing: FuelType, val known: FuelPrices) : Comparison // known: só o que serve ao motor
    data class MissingConsumption(val missing: FuelType) : Comparison
    data object NoPrices : Comparison
}
data class FuelCost(val fuel: Fuel, val price: PricePerLiter, val costPerKm: Double, val extraPerTank: Double)
```

Os nomes podem melhorar durante a implementação. O que não muda: resultado tipado, `when` exaustivo e nenhuma frase de tela no domínio.

## Cálculo

- **Custo por km** = preço do litro ÷ km/L daquele combustível no carro. As duas gasolinas usam o mesmo consumo.
- **Preços aceitos:** só os do motor do veículo. Os outros são ignorados, e a tela diz quando não sobra nenhum. Sem carro, vale a conta de um flex.
- **Motor de um tipo só:** não há vencedor, empate nem valor por tanque. A tela mostra o custo por km de cada preço. O app **nunca** indica o diesel comum no lugar do S10, nem o contrário: muitos motores exigem o S10.
- **Aviso da aditivada:** vale no flex quando a comum vence, e em motor só a gasolina quando a comum é a mais barata, porque é entre as duas que a pessoa escolhe.
- **Ordem:** do menor custo para o maior. Igualdade exata: etanol, comum, aditivada.
- **Vencedor:** o menor custo por km. A tolerância da aditivada **não** altera o vencedor.
- **Adversário:** o mais barato do **outro tipo** (etanol × gasolina).
- **Economia por tanque** = (custo/km do adversário − custo/km do vencedor) × (litros do tanque × km/L do vencedor).
- **Extra por tanque** de cada linha = a mesma conta, daquele combustível contra o vencedor.
- **Empate:** adversário ÷ vencedor − 1 **menor que 0,01**.
- **Sem carro:** etanol ÷ gasolina. Menor que 0,70, "etanol tende a compensar"; senão, gasolina. Usa a comum; sem ela, a aditivada. Sempre chamado de estimativa, nunca em reais por km.
- **Corte do carro:** consumo no etanol ÷ consumo na gasolina. Só existe em flex.
- **Uso misto:** média aritmética de cidade e estrada.

Constantes com nome, em um lugar só: `TIE_THRESHOLD = 0.01`, `ETHANOL_RULE_OF_THUMB = 0.70`, `DEFAULT_PREMIUM_TOLERANCE = 0.15`. O tanque padrão e as faixas aceitas dependem do tipo de veículo e ficam em `VehicleKind`:

| Tipo | Consumo aceito | Tanque aceito | Tanque padrão |
| --- | --- | --- | --- |
| Carro | 3 a 30 km/L | 5 a 250 L | 50 L |
| Moto | 8 a 80 km/L | 3 a 40 L | 12 L |

As faixas só barram erro de digitação. As fontes das de moto estão no comentário de `VehicleBody.kt`; vieram de resultados de busca, não da ficha do fabricante.

### Formatação

Um único `Formatters`, no lugar dos `String.format` espalhados. `Locale` `pt-BR` sempre explícito.

- Preço e valor por tanque: 2 casas. Preço lido com 3 casas mostra as 3.
- Custo por km: 2 casas. Se dois combustíveis ficarem iguais assim, **todos** aparecem com 3.
- Corte: 1 casa ("69,9%"). Razão da estimativa: inteiro ("66%").
- "Vale até R$ 4,32": arredonda **para baixo**, porque é um limite.

### Exemplo conferido

Onix: 13,3 gasolina, 9,3 etanol, tanque de 44 L. Preços: etanol 4,09, comum 6,19, aditivada 6,39.

| Combustível | R$/km | Exibido | Extra por tanque |
| --- | --- | --- | --- |
| Etanol | 0,43978 | 0,44 | — |
| Comum | 0,46541 | 0,47 | 10,49 |
| Aditivada | 0,48045 | 0,48 | 16,64 |

Resultado: etanol, economia de R$ 10,49 por tanque contra a comum. Corte: 69,9%. Com a gasolina a 6,19, o etanol vale até 4,32. Este exemplo é um teste obrigatório.

Os números acima valem para consumo digitado. Vindo da tabela, o da gasolina é corrigido pela mistura vendida nos postos: o corte do mesmo Onix passa a 72,3% e o etanol vale até 4,47. Sem carro, a regra é de 72%.

### Mistura da gasolina

O Inmetro mede o consumo com gasolina de 22% de etanol (declarado na tabela de 2026; as de 2022 a 2025 não trazem a informação no texto). Desde 01/08/2026 a comum e a aditivada têm 32% (Resolução CNPE nº 9/2026: 180 dias, até o fim de janeiro de 2027, prorrogável uma vez). Em 22/12/2026 não havia decisão sobre prorrogar. Se o percentual mudar, ajustar `PUMP_ETHANOL_SHARE` em `FuelRules`.

- Perda estimada de 3,3%, pela energia por litro. Não é medição. Fonte: [BEN 2026](https://www.epe.gov.br/sites-pt/publicacoes-dados-abertos/publicacoes/PublicacoesArquivos/publicacao-975/topico-850/BEN2026.pdf), tabela VIII.9.
- Só o consumo com tipo de uso salvo (vindo da tabela) é corrigido. O digitado não muda, e o consumo salvo nunca é reescrito.
- Carro salvo antes da 2.0 não tem tipo de uso e fica sem correção até a pessoa escolher Cidade, Misto ou Estrada na edição.
- A premium tem 25%, mas recebe a mesma correção, porque o leitor não a distingue da aditivada.

## Leitor de preços

`ScreenParser` recebe os textos na ordem da árvore, com a posição de cada um quando há, e devolve `ScreenReading`. Lê de dois jeitos, pela ordem e pela posição, e compara os dois. Os passos ficam em `domain/reading/`:

| Passo | Classe |
| --- | --- |
| Juntar o que veio em pedaços ("4," + "09", "Gasolina" + "Aditivada") | `TextJoiner` |
| Separar o texto que lista vários combustíveis | `FuelListText` |
| Dizer o que é cada texto | `Tokenizer`, com os nomes de combustível em `FuelNames` |
| Descartar extrato e comprovante | `PurchaseScreen` |
| Ler pela ordem | `SequenceReader` |
| Conferir se as posições prestam e ler por elas | `ScreenLayout`, `PositionReader`, `NameMatcher` |
| Saber onde a tela corta a lista | `VisibleArea` |
| Comparar as duas leituras | `ReadingReconciler` |
| Escolher entre os preços da tela e os de fora dela | `OffscreenQuotes` |

### Defeitos do leitor da versão 1

| Texto | Resultado hoje | Correto |
| --- | --- | --- |
| "Aditivada" sem "gasolina" | Substitui o preço da comum | Aditivada |
| "Ganhe R$ 20,00 de desconto" | Conta como preço encontrado | Ignorado |
| "1,25 km" ou "Total R$ 150,00" após gasolina | Vira preço da gasolina | Ignorado |
| "GNV" após etanol | Vira preço do etanol | GNV descartado |
| "4,199" | Cortado para 4,19 quando tem "R$"; ignorado sem | 4,199 |
| Dois postos na tela | Fica o último de cada combustível | Todos guardados, a pessoa escolhe |
| Preço normal e promocional | Fica o último | Os dois guardados |

### Regras dos textos e da ordem

1. **Normalizar:** minúsculas, sem acento, espaços simples (inclusive o inseparável).
2. **Rótulo** define o combustível atual. Ordem de verificação:

   | Contém | Combustível |
   | --- | --- |
   | gnv, gas natural, biodiesel, arla, querosene | Não suportado: fecha o atual e descarta os preços seguintes |
   | s10 | Diesel S10 |
   | diesel, s500 | Diesel (o comum) |
   | etanol, alcool | Etanol |
   | aditiv, adit, adi, adt, premium e nomes comerciais (V-Power, Podium, Grid, DT Clean, [Ipimax](https://mundodomarketing.com.br/ipiranga-lanca-linha-de-combustiveis-aditivados-ipimax), [Octapro](https://omecanico.com.br/ipiranga-lanca-octapro-com-103-octanas/)) | Aditivada |
   | gasolina, comum, regular | Comum |

   Usar limite de palavra onde houver risco de coincidência. "Etanol comum" é etanol; "gasolina C comum" é comum. Etanol aditivado conta como etanol. "GAS" e "ETA" só valem se as duas abreviações estiverem na tela, ou se houver "GAS ADT". "ETA ADT" não é lido, porque a variação sozinha diria gasolina; siglas de uma letra ("G", "D", "E") não são lidas.

   O texto precisa **começar** pelo combustível. "Histórico · Gasolina", "Posto de gasolina" e "Etanol ou gasolina?" só falam dele, e o que vem depois não é preço dele.
3. **Preço aceito:** duas ou três casas, vírgula ou ponto, com ou sem "R$", entre **R$ 1,00 e R$ 15,00**.
4. **Preço só vale se o texto for de preço.** Tirando rótulo, número e palavras de preço ("R$", "/L", "litro", "por", "de", "a partir de", "normal", "promocional", "no app"), não pode sobrar nada. Assim, "1,25 km", "Total" e "Ganhe R$ 5,00" caem fora.
5. **Agrupar:** cada aparição de um rótulo abre uma cotação, que aceita **até dois** preços. Outro rótulo, ou um texto que não seja de preço nem rótulo, fecha a cotação depois do primeiro preço. Antes do primeiro, textos como "atualizado hoje" são tolerados.
6. **Dois preços na cotação:** o maior é o normal, o menor é o promocional. Iguais contam como um.
7. **Texto duplicado:** o mesmo nó pode trazer `text` e `contentDescription` iguais. Cotações idênticas do mesmo combustível viram uma.
8. **Repetição de verdade:** duas ou mais cotações diferentes do mesmo combustível levam à escolha no widget.
9. **Valor que não é por litro.** "Total", "Saldo", "Preço médio", "Distância", "Atualizado às" e textos de desconto levam consigo o valor vizinho. Valor com sinal na frente é crédito ou desconto.
10. **Hora.** Se os preços da tela usam vírgula, "8.45" solto é hora. Sem outra pista ele é lido como preço, porque é assim que o app conferido escreve.
11. **Valores incompatíveis.** Dois preços na mesma cotação, o menor entre 40% e 70% do maior: não dá para saber qual vale, e nenhum é lido. Abaixo de 40%, o menor é um desconto. O mesmo **produto** variando mais que isso na tela inteira derruba a leitura toda, porque costuma ser troca de preços entre os nomes, e ela atinge os outros combustíveis. O mesmo vale se todo etanol lido custa mais que toda gasolina.

    A gasolina de alta octanagem (Podium, V-Power Racing, Octapro, "premium") é outro produto, embora o app a trate como aditivada: não se compara com ela, e as duas na tela viram a pergunta "qual preço?".
12. **Extrato e comprovante.** Nada é lido em três casos: um combustível conhecido ao lado de valor acima de R$ 15,00; "Créditos gerados" ou "Valor pago"; ou "Comprovante", "Sua compra", "Cupom fiscal" e "Finalizar pagamento" junto de um "Total". Sozinhos, estes últimos também são anúncio ou botão da tela do posto. Arla e outros produtos não contam, porque são vendidos por embalagem.
13. **Nome depois do preço.** Preço logo antes do primeiro rótulo e nenhum depois do último, ou só o de outro texto: a ordem daria a cada um o preço do seguinte, e não lê nada.
14. **Vários combustíveis no mesmo texto.** "GAS 5,28 ETA 4,33 GAS ADT 5,48", em um nó, na descrição de um cartão ou na linha de um print, vira um par por combustível. A regra é uma só para os dois caminhos:
    - Cada nome vem seguido dos preços dele, até dois, e não sobra mais nada no texto. "Gasolina 5,99 5,79" continua sendo o normal e o promocional.
    - Preço antes do primeiro nome, nome sem preço, três preços, distância ou nome de posto no meio: o texto inteiro é descartado, e fecha a cotação aberta.
    - "Gasolina 5,99 comum etanol 3,99" também cai: "comum" pode ser de qualquer um dos dois.
    - O combustível tirado de uma lista não recebe preços de outros textos.
    - A descrição de um cartão cujos nós de dentro trazem os mesmos nomes e preços é ignorada: são eles que têm posição de verdade.

Lista de postos com preços soltos, sem rótulo de combustível, não gera nada. Melhor dizer "Não há preços aqui" do que adivinhar.

### Diesel

A tela é lida duas vezes. Na primeira, o diesel é só mais um produto a descartar, como o GNV, e dela saem etanol e gasolinas: nada que um posto escreva sobre diesel muda o que vê quem tem carro flex ou a gasolina. A segunda conhece todos os combustíveis e só responde pelo diesel. Preços de diesel incompatíveis descartam só o diesel; se a primeira leitura rejeita a tela, nada é lido.

- **"Diesel" sem o tipo** é o comum, haja ou não um S10 na tela.
- **"S10" ou "S500" sem a palavra diesel** só vale com outro combustível na tela, porque S10 também é uma picape. Serve o nome de um combustível, ou outra variação ("S500", "Aditivada"). "Comum" não serve: pode ser o resto de "S10 comum".
- **Aditivado:** o app não tem um diesel aditivado. Com o comum do mesmo tipo na tela, só o comum é lido. Os dois como opções fariam a pessoa escolher entre dois preços sem ver que um é de outro produto, e o cartão chamaria o aditivado de "Diesel S10". Sem o comum, vale o preço do aditivado, que é o que o posto mostrou. O custo é perder, em uma lista de postos, o que só tem o aditivado.
- **Ordem:** "Diesel S500", "Diesel S10" e dois preços depois são um cabeçalho, e não o normal e o promocional do S10.

### Leitura pela posição

Cada preço procura o nome na própria linha, à esquerda ou à direita, e só então na coluna, acima ou abaixo. O nome é o **primeiro texto sem outro no meio, seja combustível ou não**: em "Gasolina 5,99  Café 4,50", o 4,50 é do café. "R$", "há 7 dias" e outros preços são transparentes. Toda distância é medida em alturas de texto, nunca em pixels.

**Antes ou depois?** Um preço entre dois nomes não diz de quem é; o conjunto diz. Os preços e nomes ligados entre si formam um grupo, e vale a única direção que dá nome a todo preço **e** preço a todo rótulo do grupo, sem deixar um preço bem mais perto do rótulo do outro lado. Grupos que provam direções opostas na mesma tela não provam nada. Se todos provam a mesma, ela também diz de quem são os preços de outros produtos. Se as duas direções servem, ou nenhuma, o preço fica em dúvida: só é lido se a ordem da árvore apontar para o rótulo claramente mais perto (1,5 vez).

**Rótulos lado a lado** valem ou caem juntos. É o que separa um cabeçalho de tabela de uma fila de filtros sobre uma lista de preços soltos. Na tabela, cada preço da linha precisa cair na coluna de um combustível diferente, e o etanol precisa ser mais barato que a gasolina.

**Quantas cotações?** Preços sem nome na linha, até dois, são o normal e o promocional. Com um texto à esquerda de cada linha, ou mais de duas linhas, cada uma é uma oferta, e a pessoa escolhe.

**Listas que rolam.** O Android corta cada caixa na borda da área que rola. O texto fora dela vem com a caixa invertida (topo 3044, base 2872), e o da borda vem só com a fatia visível. As caixas invertidas mostram onde fica a borda; sem elas, uma fatia no fim da lista serve.

- O que a borda cortou não vota na direção: o nome de um preço, ou o preço de um rótulo, pode estar do outro lado. Vale para cima, para baixo e para os lados.
- Preço cujo nome ficou fora da tela é lido só pela ordem.
- O normal e o promocional empilhados perdem o nome juntos: entre um preço e a borda, só contam um nome ou um preço que já tem o seu. Sem isso, os dois preços da aditivada que rolou para fora iam para o etanol do posto seguinte.
- Uma direção não vale se o preço da borda perde o nome por ela enquanto o rótulo encostado nele fica com um preço mais longe.
- Um preço na linha de um nome que tem outro preço solto colado, em cima ou embaixo, fica em dúvida: pode ser da coluna ao lado.
- A altura do texto é medida nos preços inteiros.
- Filtros fixos não dão nome ao preço que passa por baixo deles. O cabeçalho fixo de uma tabela dá, porque nela nenhum nome de combustível rola junto.

**Preços fora da tela.** Quem está vendo um posto vai pagar o preço dele.

| Na tela | Fora dela |
| --- | --- |
| O tipo (etanol, gasolina, diesel) tem preço visível | Os preços desse tipo são ignorados |
| Um posto só, sem combustível repetido | Entram também os outros combustíveis do tipo, até algum se repetir: é o mesmo posto, abaixo da dobra |
| O tipo não tem preço visível | Todos os de fora valem, e a pessoa escolhe se houver mais de um |

A decisão é por tipo, e não pelo motor, que o leitor não conhece. Assim, "Etanol" visível e "Gasolina" abaixo da dobra continuam dando a comparação do flex. O custo: em uma lista com vários postos na tela, um combustível que só aparece em postos fora dela não é oferecido se o tipo dele estiver visível.

**Quando a posição não vale.** Depois de rolar, as posições já vieram desatualizadas.

- Texto com caixa vazia fica sem posição, e só a ordem fala dele.
- Dois textos sem relação no mesmo lugar: há posição velha ou outra tela por baixo, e a tela inteira é lida pela ordem.
- Mais de 400 textos visíveis: a tela inteira é lida pela ordem. O custo cresce com o quadrado deles, e a leitura roda na thread da interface.
- Repetições não contam: o nó com `text` e `contentDescription`, o texto repetido no pai e a descrição de um cartão inteiro.

**Quando as duas leituras discordam:**

| Situação | Resultado |
| --- | --- |
| Concordam, ou só uma opina | Vale o que foi lido |
| A posição dá a outro texto o preço que a ordem deu ao combustível | Descartado |
| Preços diferentes para o mesmo rótulo, e só a posição explica a tela (todo preço tem dono, todo rótulo tem preço) | Vale a posição |
| Preços diferentes, e a ordem também explica a tela, ou nenhuma explica | Os dois viram opções, e a pessoa escolhe. Os outros rótulos são decididos cada um por si |
| A ordem errou onde dava para conferir | O que só ela viu, inclusive fora da tela, é descartado |

**Limites conhecidos**

- Combustíveis nas linhas e **postos** nas colunas: os dois primeiros preços passam por normal e promocional.
- Tela com barra fixa por cima da lista cai na leitura pela ordem.
- Um só combustível na tela, **sem preço**, logo acima de outro produto com o preço em cima do nome ("Etanol", "6,50", "Café"): o 6,50 é lido como do etanol. É a mesma disposição de "Gasolina", "5,99" e o endereço do posto, bem mais comum. Com outro combustível sem preço na tela, o valor é descartado.
- Coluna com o nome **embaixo** do preço, sem o preço do primeiro combustível e com todos os espaços iguais: cada nome fica com o preço de baixo. Ela é idêntica a uma lista com o nome em cima.
- Lista com o nome **embaixo** do preço que não informa o que está fora da tela: um rótulo inteiro no alto, com o preço já fora, não deixa sinal nenhum. A tela pode não ser lida, virar pergunta com opções erradas ou, mais raro, dar um preço errado sem aviso. O risco é maior com preço promocional, porque o normal e o promocional podem ficar em lados opostos da borda.
- "ETA 3,96" ou "GAS 5,28" sem a outra abreviação na tela não é lido, mesmo dentro de uma lista com outros combustíveis.
- Nome depois do preço e nenhum preço visível: nada é lido até a pessoa rolar.
- Lista com um combustível só no topo e o primeiro posto sem preço nem "--": o nome fica longe demais do primeiro preço, e nada é lido.
- Um texto desconhecido entre o nome e o preço, na linha ou à mesma distância dos dois, impede a leitura.

### Textos reais para os testes

As telas completas, reais e sintéticas, ficam em `app/src/test/resources/screens/`; ver [colecao-de-telas.md](../colecao-de-telas.md). Lidos em 22/12/2026 em um app da rede PostoAki, sem dados pessoais:

```kotlin
// Posto 1: sem gasolina comum
listOf("ETANOL COMUM", "4.44", "3.67", "OLEO DIESEL S-10", "6.24", "6.12", "GASOLINA ADITIVADA", "6.84", "5.77")
// Posto 2
listOf("ETANOL HIDRATADO COMUM", "3.97", "3.67", "GASOLINA C COMUM", "6.57", "5.77")
// Distância na lista de postos: não pode virar preço
listOf("1.7 km")
```

Esperado no posto 1: etanol 4,44 com promocional 3,67; aditivada 6,84 com promocional 5,77; diesel S10 6,24 com promocional 6,12; sem comum. O leitor atual acerta os promocionais desses dois casos só porque fica com o último preço.

## Veículo

```kotlin
data class Vehicle(
    val id: String, val name: String,
    val engine: EngineType,
    val consumption: Consumption,    // km/L por FuelType; o que falta fica ausente
    val brand: String, val model: String, val version: String,
    val tankLiters: Int?,            // null = não informado
    val usage: UsageProfile?,        // CITY, MIXED, ROAD; null = informado à mão
    val body: VehicleBody, val color: CarColor,
    val photoPath: String?,          // null = usar o desenho
    val city: Consumption?, val road: Consumption?,
    val gasolineReminderKm: Int?     // km entre tanques de gasolina pedidos pelo manual
)
```

O tipo (`VehicleKind`: carro ou moto) sai da carroceria, para não existir moto com carroceria de carro. `withMeasuredConsumption` troca o consumo de um tipo pelo medido: o veículo deixa de seguir a tabela, e o consumo do outro tipo é gravado já corrigido pela mistura, para o resultado dele não mudar.

Saem `imageUrl` (link antigo), `acceptsEthanol` e `category` como texto livre. **Seus lugares no arquivo continuam reservados.**

### Armazenamento

`VehicleStore` grava um carro por linha, em campos separados por `|`, com texto em URL encoding. Posição é contrato.

| Índice | Campo | Observação |
| --- | --- | --- |
| 0 a 3 | id, nome, gasolina, etanol | Sem mudança |
| 4 | diesel | Consumo no diesel. Ignorado quando o motor não é a diesel: linhas antigas podem trazer um |
| 5 | aceita etanol | Reservado, grava `true`. A versão atual exige um booleano aqui |
| 6 a 8 | marca, modelo, versão | Sem mudança |
| 9 | link da imagem | Reservado, grava vazio. Valor antigo é ignorado |
| 10 | carroceria | Era a categoria. Grava `hatch`, `sedan`, `suv`, `picape`, `perua`, `minivan`, `street`, `scooter`, `trail` |
| 11 | foto | Sem mudança |
| **12** | tanque | Novo |
| **13** | tipo de uso | Novo: `city`, `mixed`, `road` |
| **14** | cor | Novo |
| 15 e 16 | cidade: gasolina, etanol | Da tabela |
| 17 e 18 | estrada: gasolina, etanol | Da tabela ou digitado |
| 19 | motor | `flex`, `gasoline`, `diesel`. Ausente ou vazio: flex. Desconhecido: linha ilegível, preservada |
| 20 | lembrete de gasolina | Em km. Vazio: sem lembrete |
| 21 e 22 | cidade e estrada: diesel | |

A leitura atual descarta a linha se `parts.size !in 6..12`. **Subir o limite na mesma alteração que grava os campos novos**, ou os carros somem. Aceitar qualquer tamanho a partir de 6 e ignorar o excedente.

Migração na leitura, sem etapa separada:

| Dado antigo | Vira |
| --- | --- |
| `car`, `Carro`, vazio ou desconhecido | Hatch |
| `Hatch`, `Sedan`, `SUV`, `Picape` | O equivalente |
| `Utilitário` | Minivan |
| Campo de tanque **ausente** | Valor de `default_tank_capacity`, o ajuste global antigo |
| Campo de tanque **presente e vazio** | Não informado: usa o padrão do tipo de veículo no cálculo |
| Cor ausente | Vermelho |
| Uso ausente | Não informado |
| `acceptsEthanol = false` | Consumo de etanol tratado como ausente |

Outras correções:

- **Separar salvar de selecionar.** Hoje `save()` também seleciona, e editar troca o carro em uso. `add()` seleciona o novo; `update()` mantém a posição na lista e a seleção.
- **Linha ilegível não pode ser apagada.** Hoje ela é ignorada na leitura e some na próxima gravação. Preservar a linha original ao regravar e registrar a falha.
- `getSelectedVehicle()` grava dentro de uma leitura. A escolha do substituto acontece ao excluir.
- Excluir apaga também o arquivo da foto. Foto trocada ou removida é apagada só **depois** de gravar o carro.
- Codificar e decodificar ficam em `VehicleCodec`, puro, com testes de linhas de todos os tamanhos já gravados.

Voltar para a versão antiga depois de atualizar faz os carros sumirem lá, porque ela recusa mais de 12 campos. O Android não permite esse retorno em instalação normal, mas vale para testes.

### Outros dados guardados

| Dado | Onde | Observação |
| --- | --- | --- |
| Última leitura: preços, cashback, data e hora, pacote do app, origem (tela, digitada ou print) | `LastReadingStore` | Só preços. Nunca o texto da tela. O nome do app é resolvido na hora de mostrar |
| Posição do botão: lado e altura proporcional | `SettingsStore` | Aproveita `widget_position` na primeira vez |
| Tema | `SettingsStore` | Sistema, claro, escuro |
| Avisar da aditivada e valor | `SettingsStore` | `premium_gasoline_tolerance` continua; chave nova só para ligar e desligar |
| Lembrete de gasolina dispensado, por veículo | `SettingsStore` | Vale até o próximo abastecimento ou até o intervalo mudar. Não vai no backup |
| Abastecimentos | Banco `tanquecerto_history` | Combustível, preço, cashback, litros, valor, km, tanque cheio e a outra opção com o rendimento do dia |
| Preços lidos da tela, por app, combustível e dia | Banco `tanquecerto_history` | Até 180 dias. Digitados e de print não entram. Restaurar um backup também apaga os vencidos |

Os três arquivos de preferências, `fuel_float_preferences`, `tanquecerto_settings` e `tanquecerto_last_reading`, e as chaves existentes não mudam de nome.

O backup leva veículos, fotos, ajustes, apps escolhidos, abastecimentos e preços lidos. A última leitura e o registro detalhado ficam de fora.

## Catálogo do Inmetro

`inmetro_veiculos.json`: 5.197 registros, de 2009 a 2026, com marca, modelo, ano, versão e quatro consumos. **Não tem** tanque, carroceria nem cor.

### Correções

| Problema | Tamanho | O que fazer |
| --- | --- | --- |
| Marcas duplicadas | VW (347) e Volkswagen (324); Citroen (169) e Citroën (36) | Unificar no arquivo: Volkswagen e Citroën |
| Marcas em maiúsculas | Quase todas | Nome próprio correto: Chevrolet, BMW, CAOA Chery, Mercedes-Benz |
| `normalizedName()` estraga siglas | "HB20X" vira "Hb20x" | Remover a conversão. Nome certo no arquivo, com regra e exceções testadas |
| Versão no lugar do modelo | Ao menos 70 registros; 55 Chevrolet de 2017 a 2019, e também JAC, Mercedes, Renault, Toyota e VW | Recuperar o modelo na tabela oficial. Sem comprovação, **remover** |
| Sufixo no modelo | "ONIX (MY19)", "Hatch (modelo" | Limpar o sufixo |
| Consumos impossíveis | 5 registros: Haval H6 2026 (2), L200 Triton 2016, Gol 2009 e Arrizo 5 E 2022, com 39,3 km/L | Conferir no PDF oficial. Sem comprovação, remover |
| Razão fora de 60 a 80% | Outros 31: Chery, Honda City, Land Rover | Ao menos um dos ciclos entre 57% e 60%. São plausíveis: manter |
| Versões com o mesmo nome | 120 nomes repetidos em 251 registros, **todos com consumo diferente** (até 21% na gasolina, na cidade). `distinctBy { displayName() }` guarda só o primeiro e esconde os outros 131 | Remover o `distinctBy`. A lista mostra todas, e o consumo na linha é o que as diferencia. Só registros iguais em tudo viram um |

**Nunca inventar consumo ou modelo.** Dado sem fonte sai do catálogo, e a busca oferece o cadastro à mão. Registrar o que foi corrigido e removido em `docs/inmetro-pbev-data.md`.

### Leitura e busca

- `CatalogParser` recebe o texto e devolve registros **e a lista de rejeitados**. Em desenvolvimento e teste, rejeitado é falha. Hoje some em silêncio.
- `org.json` não funciona em teste JVM com o `android.jar`. Incluir `testImplementation("org.json:json:<versão>")`, só para teste.
- Um teste lê o arquivo real e garante: nenhum rejeitado, nenhuma marca duplicada, nenhum modelo que comece por cilindrada, razão entre 0,55 e 0,85 em todos e nenhum consumo fora de 3 a 30 km/L (corrigidos os impossíveis, o maior é 18,5).
- `CatalogSearch`: ignora acento, maiúsculas e hífen. Toda palavra digitada precisa casar com o início de alguma palavra de marca, modelo, versão ou ano. Ordem: modelo exato, ano mais novo, versão. "vw" encontra Volkswagen; "2022" encontra "2021/2022".
- `VersionDetails` extrai câmbio (~97% dos registros) e cilindrada (~99%). O que não reconhecer fica de fora. **Turbo não vira filtro**: parte dos carros só traz o nome comercial.

## De onde vem cada dado mostrado

| Dado | Origem | Limite |
| --- | --- | --- |
| Preços | Texto da tela, lido no toque, ou digitado | Depende do app do posto |
| Consumo | Inmetro ou digitado | Medida de laboratório; o real varia |
| Tanque | Digitado, ou o padrão: 50 L no carro, 12 L na moto | O Inmetro não informa |
| Economia por tanque | Calculada | Estimativa, pelos dois itens acima |
| Carroceria e cor | Escolha da pessoa | Começa em hatch vermelho |
| Nome do app do posto | `PackageManager` | É o nome da rede, não "PostoAki" |
| Apps de combustível | Deduzidos pelo nome | Pode errar |
| Estado do widget | Android | Ligar sempre passa pela Acessibilidade |
