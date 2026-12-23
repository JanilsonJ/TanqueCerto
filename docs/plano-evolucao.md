# Plano de execução da evolução

Como a lista de [evolucao.md](evolucao.md) vira código: decisões tomadas, contratos entre as partes e ordem do trabalho. Feito em 22/12/2026, com o usuário ausente e autorizando mudanças estruturais, pesquisa, commits e uso livre do aparelho de teste.

## Decisões

| # | Decisão | Motivo |
| --- | --- | --- |
| D1 | O app continua sem internet | Nenhuma tarefa precisa dela |
| D2 | Quarta aba, "Gastos", entre Início e Garagem. Viagem e gasto por mês mudam para ela | O histórico passa a existir. O Início fica com o que depende dos preços lidos |
| D3 | Room no histórico; carros e ajustes continuam em `SharedPreferences` | O volume está nos abastecimentos. Os carros são lidos de forma síncrona pelo serviço e pelas telas, e mudar isso não traz ganho |
| D4 | Vírgula do teclado Samsung: sem mudança | Já estava recomendado; o ponto funciona |
| Diesel | O leitor passa a ler diesel, em dois combustíveis: diesel e diesel S10 | Digitar sempre tiraria o sentido do widget. O S10 é obrigatório em muitos veículos, então o app mostra o custo de cada um e **nunca recomenda** trocar um pelo outro |
| Tipo de veículo | Sai da carroceria (`VehicleBody.kind`), não é campo próprio | Não existe combinação incoerente, como moto com carroceria sedan |
| Consumo | Um valor por tipo de combustível, em `Consumption` | Carro com um consumo só e diesel cabem no mesmo modelo, sem campos nulos por combinação |
| Build | Kotlin embutido do AGP 9, KSP, cache e execução paralela | As opções antigas saem no AGP 10 e geravam aviso a cada build |
| Testes do banco | Instrumentados, no aparelho | Robolectric continua fora. As regras ficam em `domain/`, testadas na JVM |

## Contratos

Nomes que mais de uma parte usa. Mudança neles é decidida pela coordenação.

```kotlin
// domain/Fuel.kt
enum class FuelType { ETHANOL, GASOLINE, DIESEL }
enum class Fuel(val type: FuelType) { ETHANOL, REGULAR, PREMIUM, DIESEL, DIESEL_S10 }
enum class EngineType(val fuelTypes: List<FuelType>) { FLEX, GASOLINE, DIESEL }   // + val fuels: List<Fuel>

// domain/Vehicle.kt
enum class VehicleKind { CAR, MOTORCYCLE }                 // com as faixas aceitas e o tanque padrão
enum class VehicleBody(val kind: VehicleKind) { HATCH, SEDAN, SUV, PICKUP, WAGON, MINIVAN, STREET, SCOOTER, TRAIL }
data class Consumption(byType: Map<FuelType, Double>)      // operator get(type): Double?
data class Vehicle(id, name, engine, consumption, ..., city: Consumption?, road: Consumption?, gasolineReminderKm: Int?)

// domain/Comparison.kt
data class SingleFuel(val ranking: List<FuelCost>) : Comparison   // gasolina ou diesel: custo, sem vencedor
// MissingPrice.known pode vir vazio: os preços lidos não servem ao carro.

// domain/history/
data class Refuel(id, vehicleId, atMillis, fuel, price, cashback, milliliters, totalCents, odometerKm?, fullTank, missedPrevious, compared: ComparedFuel?)
data class ComparedFuel(fuel, price, relativeYield)        // o que a outra opção custaria: base da economia
```

- Dinheiro em centavos, preço em milésimos, volume em mililitros. `Double` só em consumo e custo por km.
- Preço de outro tipo de motor não some da leitura: fica guardado e cada carro usa os seus.
- `data/history/HistoryRepository` é a única porta para o banco. Um executor próprio, resposta na thread principal, `observe` no formato das outras lojas.
- Apagar um carro apaga os abastecimentos dele, com aviso na confirmação.

## Regras novas

**Consumo real (3.5).** De um tanque cheio até o próximo, com km nos dois: distância ÷ litros postos depois do primeiro. O trecho é descartado se algum abastecimento dele for de outro tipo, se houver outro tipo desde o tanque cheio anterior ao primeiro, se houver "faltou registro", se o km não crescer ou se o resultado sair da faixa do veículo ou ficar a menos da metade ou a mais de 1,6 vez o consumo cadastrado. Média pelos litros, dos últimos cinco trechos. Aparece com um trecho; oferecer ao carro, só com dois.

**Economia (4.1).** Litros × (preço da outra opção ÷ rendimento relativo − preço pago). O rendimento é o do dia do abastecimento, guardado junto: corrigir o carro depois não reescreve o passado. Sem a outra opção conhecida, o abastecimento fica fora da economia e a tela diz isso.

**Preço bom (3.6).** Só leituras de tela, por app e combustível, dos últimos 90 dias. O mesmo preço no mesmo dia conta uma vez. A média aparece a partir de cinco leituras em ao menos três dias; "na média" é até 2% de diferença. Leituras com mais de 180 dias são apagadas.

**Cashback (3.7).** Por litro, digitado, por combustível. A conta usa o preço líquido; a tela mostra o preço da bomba e o desconto.

**Backup (2.3).** Um JSON com `format`, `version` e `kind` (`backup` ou `vehicle`). O completo leva carros, fotos, ajustes, apps, abastecimentos e leituras. O de um carro vai sem foto e sem histórico, e sempre entra com identificador novo. Nada é gravado antes de o arquivo inteiro ser validado e a pessoa confirmar.

## Ondas

No máximo três agentes por vez, cada um em seu worktree, por causa da memória. A coordenação integra, roda a verificação completa, confere no aparelho e commita. Manifesto, Gradle, `CLAUDE.md`, `README.md` e `docs/` são só dela.

| Onda | Partes |
| --- | --- |
| 1 | **Fundação**: motor, tipo de veículo, consumo, codec e comparação, com as telas atuais funcionando · **Histórico**: regras e Room · **Leitor**: posição na tela, diesel e coleção de telas |
| 2 | **Cadastro**: motos, desenhos, motor único e diesel · **Backup**: exportar, importar e compartilhar · **Gastos**: aba, lista, formulário, consumo real e resumo do mês |
| 3 | **Início e cartão**: "Abasteci", custo de motor único, preço bom, cashback e desvio · **Tela inicial do celular** e lembrete do manual · **Print**: medir o ML Kit e só então decidir |
| 4 | Chave própria, conferência completa no aparelho, revisão por agentes que não escreveram o código, documentação e versão 3.0 |

Cada onda termina com revisão independente e correção do que ela confirmar.

## Fica na lista

- **0.1** depende de ato do governo até o fim de janeiro de 2027.
- A cópia da chave de assinatura para fora do computador só o usuário pode fazer.
- Compartilhar pelo WhatsApp, que não está no aparelho de teste.
- As tarefas de publicação.

## Resultado em 23/12/2026

As quatro ondas estão na `master`, na versão 3.0.

**Conferido no aparelho** (Galaxy Note 10+, Android 12), com telas de posto simuladas e com um app da rede PostoAki:

- Exportar, desinstalar, instalar a versão final com a chave própria e importar devolveu veículos, ajustes, apps, abastecimentos e preços idênticos. A versão de desenvolvimento e a final se instalam uma por cima da outra.
- Cartão, "Abasteci", média de preços, cashback, desvio, lembrete, print, widget da tela inicial, conflito e arquivos recusados na restauração.
- Tema claro e escuro, fonte em 200% no Início e no cartão.

**Não conferido:**

- TalkBack, e o app em celular com Android 13 ou mais novo depois da versão 2.0.
- Queda do app no meio de "Substituir tudo": só há teste automático.
- App de posto real com vários combustíveis em um texto só. Os limites do leitor estão em [redesign/dominio-e-dados.md](redesign/dominio-e-dados.md).
