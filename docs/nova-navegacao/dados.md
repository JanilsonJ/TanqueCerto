# Histórico de comparações

## O que muda

Hoje existem dois registros de preço:

| Onde | O que guarda | Para quê |
| --- | --- | --- |
| `LastReadingStore` | Só a última comparação, de qualquer origem | Preencher a gaveta, Resultado, atalhos e o widget da tela inicial |
| Tabela `price_readings` | Preços **lidos da tela**, por app, sem repetir preço no mesmo dia | "Esse preço está bom?" |

Nenhum serve para a tela nova: o primeiro guarda uma só, e o segundo não tem digitados nem prints, não diz quais preços foram vistos juntos nem qual venceu.

**Decisão:** acrescentar um terceiro registro, as **comparações**, e deixar os outros dois como estão. Não juntar com `price_readings`: a média por app depende das regras dela (sem repetição e sem preço digitado, que pode ser de outro posto).

A consequência é ter duas médias diferentes. Os textos as separam: Resultado fala em "últimas 12 leituras deste app"; o Histórico, só em "média", ao lado do gráfico que a mostra.

## Domínio

Em `domain/history/PriceComparison.kt`, sem Android:

```kotlin
data class PriceComparison(
    val id: String,
    val atMillis: Long,
    val source: ReadingSource,
    val appPackage: String?,   // obrigatório quando source é SCREEN
    val prices: FuelPrices,    // nunca vazio; só os que servem ao motor na hora
    val best: Fuel?            // o vencedor na hora; nulo em empate, estimativa ou preço sem par
)
```

- O construtor recusa valores incoerentes, como `Refuel` e `PriceReading`: sem preço, data não positiva, `best` fora de `prices`, `SCREEN` sem app.
- `ReadingSource` muda de `data/` para `domain/`, porque o domínio passa a usá-la. **Os nomes dos valores não mudam**: são gravados.
- `best` é o do momento. Corrigir o consumo do carro depois não reescreve o passado, a mesma regra da economia dos abastecimentos. Só `Comparison.Winner` tem `best`.

## Banco: versão 2

```sql
comparisons(id TEXT PRIMARY KEY, at_millis INTEGER, source TEXT, app_package TEXT NULL, best_fuel TEXT NULL)
  índice em at_millis
comparison_prices(comparison_id TEXT, fuel TEXT, price_thousandths INTEGER, cashback_thousandths INTEGER NULL)
  chave (comparison_id, fuel); apaga em cascata com a comparação
```

- A migração 1 → 2 só cria as tabelas. `refuels` e `price_readings` não são tocadas.
- **O histórico novo começa vazio.** Não reconstruir a partir de `price_readings`: ela descarta repetições, e as comparações sairiam incompletas.
- Exportar `app/schemas/.../2.json` e testar a migração com `MigrationTestHelper` (`room-testing` já é dependência), a partir de um banco 1 com dados.
- Enum desconhecido: a linha é ignorada e preservada, como nas outras tabelas.

## Gravação

Tudo passa pelo `HistoryRepository`. Operações novas: guardar uma comparação e carregar todas. Quem observa preços (`observePriceReadings`) também é avisado das comparações.

| Origem | Quando gravar |
| --- | --- |
| Digitada | Ao enviar a gaveta |
| Print | Depois de a pessoa conferir (`ScreenshotActivity.finishWith`) |
| Cartão flutuante | No fim da sessão do cartão, nos mesmos pontos em que hoje roda `savePriceReadings` em `ResultCardController`. Antes disso a pessoa ainda pode corrigir. Usar `pricesToRemember`, que já marca `TYPED` quando ela mexeu em algum preço |

**Repetição.** Se a mais recente for do mesmo dia, da mesma origem e do mesmo app, com os mesmos preços e cashback, não cria outra: só atualiza a hora e o `best`. "Ler de novo" três vezes no mesmo posto é uma linha.

**Só o cashback.** Pôr ou tirar o cashback de uma leitura já guardada (mesma hora, origem, app e preços de bomba) atualiza o registro dela; não cria uma segunda linha.

**Enviar a gaveta sem mudar nada.** Hoje `readingWith` transforma os preços repetidos em "digitados agora", e isso apagaria a origem verdadeira e criaria uma comparação falsa. Passa a ser: iguais à última leitura **e** do mesmo dia, ela continua valendo, com a origem e a hora dela, e Resultado abre com ela. A comparação dela é pedida ao histórico assim mesmo: se já está lá, é a mesma linha; se foi apagada ou não chegou a ser gravada, volta. Em outro dia, vale como preço novo, digitado agora.

**Prazo.** 180 dias (`PriceHistory.RETENTION`), apagado ao gravar, ao ligar o serviço e quando o Início ou o Histórico voltam à frente, antes de lerem, junto com `price_readings`.

**Data futura.** Mais de um dia além de agora (`PriceHistory.FUTURE_TOLERANCE`) é relógio adiantado ou arquivo editado. Não conta como a mais recente nem nas contas da tela, e não entra pela restauração.

**Apagar.** "Apagar preços guardados" limpa as duas tabelas. A última leitura e os abastecimentos ficam.

Falha ao gravar não bloqueia o resultado: é registrada no log, e a frase "Esta comparação foi guardada" não aparece.

## Contas da tela

Função pura em `domain/history`, com teste. Para o combustível escolhido, sobre as comparações dos últimos 90 dias (`PriceHistory.WINDOW`):

- **Ponto do gráfico:** um por dia, o último preço do dia. Preço da bomba, sem descontar cashback.
- **Último preço:** o ponto mais recente. O título diz a data: "hoje", "ontem" ou "em 13/12". Se só houver preço com mais de 90 dias, ele aparece com a data, sem gráfico, média, menor nem maior.
- **Média:** dos pontos anteriores ao último. Aparece com pelo menos 5 (`MIN_READINGS`). Como há um ponto por dia, já são cinco dias.
- **Etiqueta:** diferença do último para a média; até 2% é "Na média". Sem média, não há etiqueta. A porcentagem é arredondada para inteiro.
- **Menor e maior:** incluem o último.

A lista mostra tudo que está guardado, até 180 dias, e não segue o combustível escolhido.

Exemplo conferido, igual ao da imagem: pontos 4,29, 4,35, 4,45, 4,19, 4,24, 4,19, 4,09, 4,59 e 4,09, e último 4,09. Média de 4,276, mostrada como R$ 4,28; 4% abaixo; menor 4,09 e maior 4,59.

## Backup

Dado novo exige decisão explícita: **as comparações entram no backup completo**, e não no de um veículo.

- Chave nova `comparisons`, lista **opcional**: arquivo da versão 3.0 não a tem e precisa continuar abrindo. `JsonFields.items` recusa lista ausente, então é preciso uma leitura opcional.
- `BackupKeys.VERSION` continua 1: campo novo opcional não muda o sentido dos outros. A versão 3.0, ao abrir um arquivo novo, ignora as comparações sem avisar.
- O decodificador trata o arquivo como hostil: origem, combustível, preço, data, nome de pacote e id repetido são conferidos. `BackupSection` ganha um valor, e `BackupText` o nome dele.
- **Juntar** acrescenta as que faltam, pelo id. **Substituir** troca tudo. As com mais de 180 dias ou de data futura não entram, nem as leituras da tela.
- A tela de conferência conta as comparações, `ImportReview.isEmpty` as considera, e a restauração interrompida (`PendingHistory`) as leva.

## Textos de privacidade

O serviço passa a guardar mais do que os textos atuais dizem. **Mudar no mesmo commit da gravação.** O que muda em cada um:

| Texto | Precisa dizer |
| --- | --- |
| `onboarding_data_text` | "Os preços lidos ou digitados ficam salvos neste celular, com a data e o app em que foram obtidos: os da última comparação e um histórico de até 180 dias, para você acompanhar os preços e o app dizer se um deles está bom. Dá para apagar o histórico quando quiser." O resto do texto continua |
| `about_reads_text` | "Os preços lidos, digitados ou de um print ficam em um histórico de até 180 dias, com a data e a origem. Ele pode ser apagado em Histórico de preços, no Início." |
| `accessibility_description` | "Só os preços ficam salvos nele: os últimos e um histórico de até 180 dias, com a data, a origem e o app." |
| `price_history_delete_text` | "Os preços lidos, digitados e de prints dos últimos 180 dias serão apagados, e as médias começam do zero. Veículos, abastecimentos e a última comparação ficam. Não dá para desfazer." |
| `README.md` | O parágrafo que hoje diz que só os lidos da tela vão para o histórico |

O texto da tela lida continua sem ser guardado, e nada disso sai do celular sem a pessoa exportar.
