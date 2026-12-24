# Domínio e leitor de preços

As regras do app como estão no código: `domain/`, sem Android e com testes na JVM, e `data/`, que grava. Se este texto divergir do código, vale o código; corrija o texto.

- Telas e componentes: [design-system.md](design-system.md).
- Cartão e botão flutuantes: [overlay-maintenance.md](overlay-maintenance.md).

## Combustíveis e preços

- `FuelType`: etanol, gasolina e diesel. `Fuel`: etanol, comum, aditivada, diesel (o comum, S500) e diesel S10. `EngineType`: flex, gasolina e diesel. GNV é descartado pelo leitor.
- `PricePerLiter` guarda milésimos inteiros: 4,09 é 4090. Os limites (empate, ordem, regra sem veículo) são decididos com `BigDecimal`.
- `FuelPrices` traz um preço por combustível e o cashback por litro. **O cashback entra na conta, mas toda tela mostra o preço da bomba.**
- `Comparison` é um tipo selado: `Winner`, `Tie`, `SingleFuel`, `Estimate`, `MissingPrice`, `MissingConsumption` e `NoPrices`. Decidir com `when` exaustivo. O domínio não traz texto de tela.

## Cálculo

`FuelComparator`, com as constantes em `FuelRules`.

- **Custo por km** = preço sem o cashback ÷ km/L no posto (`pumpKmPerLiter`). As duas gasolinas usam o mesmo consumo.
- **Preços aceitos:** só os do motor. Sem veículo, vale a conta de um flex.
- **Ordem:** do menor custo ao maior; igualdade exata, na ordem etanol, comum, aditivada.
- **Adversário:** o mais barato do **outro tipo**. Economia por tanque = diferença de custo por km × litros do tanque × km/L do vencedor. O extra de cada linha é a mesma conta contra o vencedor.
- **Empate:** diferença relativa entre os dois tipos **menor que** 1%.
- **Motor de um tipo só:** há custo por km, nunca vencedor. Diesel comum e S10 nunca se substituem, porque a escolha depende do motor.
- **Sem veículo:** razão entre etanol e gasolina, contra a regra dos 70% ajustada pela mistura (72%). Usa a comum; sem ela, a aditivada. É sempre chamada de estimativa e nunca sai em reais por km.
- **Aviso da aditivada:** só quando a comum é a mais barata e a diferença cabe na tolerância (padrão R$ 0,15; de 0,05 a 1,00; pode ser desligado). Não muda o vencedor.
- **Vale até** (`maxEthanolPrice`): arredonda para baixo ao centavo, porque é um limite.
- **Uso misto:** média aritmética de cidade e estrada.

| Tipo (`VehicleKind`) | Consumo aceito | Tanque aceito | Tanque padrão |
| --- | --- | --- | --- |
| Carro | 3 a 30 km/L | 5 a 250 L | 50 L |
| Moto | 8 a 80 km/L | 3 a 40 L | 12 L |

As faixas só barram erro de digitação. Preço: R$ 1,00 a R$ 15,00. Etanol rendendo o mesmo que a gasolina ou mais, ou menos da metade, gera um aviso e não bloqueia.

**Exemplo coberto por teste.** Onix com 13,3 km/L na gasolina e 9,3 no etanol, digitados, tanque de 44 L, etanol a 4,09, comum a 6,19 e aditivada a 6,39: R$ 0,43978, 0,46541 e 0,48045 por km. Vence o etanol, com R$ 10,49 a menos por tanque; o limite é 69,9%, e com a gasolina a 6,19 ele vale até 4,32. Com o consumo da tabela, o limite passa a 72,3% e ele vale até 4,47.

### Outras contas

| Conta | Regra |
| --- | --- |
| Quanto rodo (`FuelBudget`) | Preço da bomba: o cashback volta depois e não põe litros no tanque |
| Gasto por mês (`MonthlyEstimate`) | 52 semanas ÷ 12 meses. Já desconta o cashback |
| Viagem (`TripCalculator`, `CostSplit`) | Centavos inteiros. Paradas supõem saída de tanque cheio. Na divisão, quem paga um centavo a mais fecha a soma |
| Desvio (`DetourCalculator`) | Os km a mais já são o total, ida e volta. O combustível do desvio custa o preço de lá. O máximo de km é arredondado para baixo |

### Formatação

Tudo em `ui/common/Formatters`, sempre pt-BR, meio para cima, com espaço que não quebra entre o número e a unidade.

- Preço: 2 casas, ou 3 se houver milésimo. Valor por tanque: 2.
- Custo por km: 2 casas. Se dois ficarem iguais assim, **todos** saem com 3.
- Limite do veículo: 1 casa. Razão da estimativa: inteira. Consumo: 1 ou 2.
- Data: "13 dez", com o ano só quando é de outro.

### Mistura da gasolina

O Inmetro mede com gasolina de 22% de etanol (`TABLE_ETHANOL_SHARE`). A comum e a aditivada dos postos têm 32% (`PUMP_ETHANOL_SHARE`) desde 01/08/2026: Resolução CNPE nº 9/2026, por 180 dias, até o fim de janeiro de 2027, prorrogável uma vez. Se o percentual mudar, ajustar a constante e os testes.

- A perda é estimada em 3,3%, pela energia por litro. **Não é medição.** Fonte: [BEN 2026](https://www.epe.gov.br/sites-pt/publicacoes-dados-abertos/publicacoes/PublicacoesArquivos/publicacao-975/topico-850/BEN2026.pdf), tabela VIII.9.
- Só é corrigido o consumo que veio da tabela, isto é, com tipo de uso salvo. O digitado não muda, e o consumo salvo nunca é reescrito.
- Carro de versão antiga, sem tipo de uso, fica sem correção até a pessoa escolher Cidade, Misto ou Estrada.
- A premium tem 25%, mas recebe a mesma correção: o app a trata como aditivada.

## Leitor de preços

`ScreenParser.parse` recebe os textos na ordem da árvore, com a posição quando há. Lê de dois jeitos, pela ordem e pela posição, e concilia. **Na dúvida, o preço é descartado: preço errado é pior que nenhum.** Os passos ficam em `domain/reading/`:

| Passo | Classe |
| --- | --- |
| Juntar o que veio em pedaços ("4," e "09") | `TextJoiner` |
| Separar o texto que lista vários combustíveis | `FuelListText` |
| Dizer o que é cada texto | `Tokenizer`, `FuelNames` |
| Descartar extrato e comprovante | `PurchaseScreen` |
| Ler pela ordem | `SequenceReader` |
| Conferir as posições e ler por elas | `ScreenLayout`, `PositionReader`, `NameMatcher` |
| Saber onde a tela corta a lista | `VisibleArea` |
| Comparar as duas leituras | `ReadingReconciler` |
| Escolher entre os preços da tela e os de fora dela | `OffscreenQuotes` |

As telas de teste e como colher novas: [colecao-de-telas.md](colecao-de-telas.md).

### Textos e ordem

1. **Rótulo.** O texto, sem acento nem maiúsculas, precisa **começar** pelo combustível e tolera até duas palavras desconhecidas. "Posto de gasolina" só fala dele, e o preço seguinte não é dele.

   | Contém | Vira |
   | --- | --- |
   | gnv, gás natural, biodiesel, arla, querosene | Não suportado: os preços seguintes são descartados |
   | s10 / diesel, s500 | Diesel S10 / diesel |
   | etanol, álcool | Etanol, inclusive o aditivado |
   | aditivada e abreviações (adi, adt, adit), premium, V-Power, Podium, DT Clean, Octapro, Ipimax Pro; Grid e Ipimax só junto de "gasolina" | Aditivada |
   | gasolina, comum, regular | Comum |

   Texto com dois combustíveis, "gel" ou "clube" não dá nome a nada. "GAS" e "ETA" só valem com as duas na tela, ou se houver "GAS ADT".
2. **Preço:** duas ou três casas, vírgula ou ponto, com ou sem "R$", de R$ 1,00 a R$ 15,00. Tirando rótulo, número e palavras de preço, não pode sobrar nada no texto: "1,25 km", "Total" e "Ganhe R$ 5,00" caem fora.
3. **Cotação:** cada rótulo abre uma, com até dois preços. O maior é o normal; o menor, o promocional. Cotações iguais do mesmo combustível viram uma; diferentes levam à escolha da pessoa.
4. **Valor que não é por litro:** total, saldo, média, distância, "atualizado às" e desconto levam consigo o valor vizinho. Valor com sinal na frente é crédito ou desconto.
5. **Hora:** se os preços da tela usam vírgula, "8.45" solto é hora.
6. **Valores incompatíveis:** dois preços na mesma cotação, o menor entre 40% e 70% do maior, descartam a cotação; abaixo de 40%, o menor é um desconto. O mesmo produto variando mais que isso na tela, ou o etanol mais barato custando igual ou mais que a gasolina mais cara, derruba a leitura inteira: costuma ser troca de preços entre os nomes. A gasolina de alta octanagem não se compara com a aditivada; as duas na tela viram a pergunta "qual preço?".
7. **Extrato e comprovante:** nada é lido com combustível ao lado de valor acima de R$ 15,00, com "Créditos gerados" ou "Valor pago", nem com "Comprovante", "Sua compra", "Cupom fiscal" ou "Finalizar pagamento" junto de um total.
8. **Nome depois do preço:** preço logo antes do primeiro rótulo e nenhum depois do último. A ordem daria a cada nome o preço do seguinte, e não lê nada.
9. **Vários combustíveis no mesmo texto** ("GAS 5,28 ETA 4,33"): um par por combustível, se cada nome vier seguido dos preços dele e não sobrar mais nada. Senão, o texto inteiro cai.

Lista de preços soltos, sem nome de combustível, não gera nada.

### Diesel

A tela é lida duas vezes. Na primeira, o diesel é só um produto a descartar, e dela saem etanol e gasolinas: nada que um posto escreva sobre diesel muda o que vê quem tem flex. A segunda só responde pelo diesel.

- "Diesel" sem o tipo é o comum. "S10" ou "S500" sem a palavra diesel só valem com outro combustível na tela: S10 também é uma picape.
- O app não tem diesel aditivado. Com o comum do mesmo tipo na tela, só o comum é lido; sem ele, vale o preço do aditivado.

### Posição

Cada preço procura o nome na própria linha e, só depois, na coluna, até 4 alturas de texto. O nome é o **primeiro texto sem outro no meio**, seja combustível ou não. Toda distância é medida em alturas de texto, nunca em pixels.

- **Antes ou depois?** Vale a única direção que dá nome a todo preço e preço a todo rótulo do grupo. Se servem as duas, ou nenhuma, o preço só é lido quando a ordem aponta para o rótulo claramente mais perto (1,5 vez).
- **Tabela:** rótulos lado a lado valem ou caem juntos. Cada preço da linha precisa cair na coluna de um combustível diferente.
- **Quantas cotações?** Até dois preços sem nome na linha são o normal e o promocional. Com um texto à esquerda, ou mais de duas linhas, cada linha é uma oferta.
- **Borda da lista:** o que ela cortou não vota na direção, e preço cujo nome ficou fora da tela é lido só pela ordem.
- **Quando a posição não vale:** texto com caixa vazia fica sem posição. Dois textos sem relação no mesmo lugar, ou mais de 400 textos, fazem a tela inteira ser lida pela ordem.

**Preços fora da tela.** Quem vê um posto vai pagar o preço dele.

| Na tela | Fora dela |
| --- | --- |
| O tipo tem preço visível | Os preços desse tipo são ignorados |
| Um posto só, sem combustível repetido | Entram também os outros combustíveis do tipo, até algum se repetir |
| O tipo não tem preço visível | Todos os de fora valem, e a pessoa escolhe se houver mais de um |

**Quando ordem e posição discordam**

| Situação | Resultado |
| --- | --- |
| Concordam, ou só uma opina | Vale o que foi lido |
| A posição dá a outro texto o preço que a ordem deu ao combustível | Descartado |
| Preços diferentes, e só a posição explica a tela inteira | Vale a posição |
| Preços diferentes nos outros casos | Os dois viram opções, e a pessoa escolhe |
| A ordem errou onde dava para conferir | O que só ela viu é descartado |

### Print

`ScreenshotParser` conserta o que o reconhecimento erra **em volta** do número ("RS 5,69", "5,59/IL") e usa o mesmo leitor. Algarismo nunca é corrigido, linha sem posição sai, e com posições que se atropelam nada é lido. A pessoa sempre confere os preços antes de comparar.

### Limites conhecidos

- Combustíveis nas linhas e **postos** nas colunas: os dois primeiros preços passam por normal e promocional.
- Tela com barra fixa por cima da lista cai na leitura pela ordem.
- Um combustível só na tela, **sem preço**, logo acima de outro produto com o preço em cima do nome ("Etanol", "6,50", "Café"): o 6,50 é lido como do etanol.
- Coluna com o nome **embaixo** do preço, sem o preço do primeiro combustível e com espaços iguais: cada nome fica com o preço de baixo.
- Lista com o nome **embaixo** do preço que não informa o que está fora da tela: pode não ser lida, virar pergunta com opções erradas ou, mais raro, dar um preço errado sem aviso. O risco cresce com preço promocional.
- "ETA 3,96" ou "GAS 5,28" sem a outra abreviação na tela não é lido.
- Nome depois do preço e nenhum preço visível: nada é lido até a pessoa rolar.
- Combustível só no topo da lista e o primeiro posto sem preço: o nome fica longe demais, e nada é lido.
- Um texto desconhecido entre o nome e o preço impede a leitura.
- Vários postos na tela: combustível que só aparece fora dela não é oferecido se o tipo dele estiver visível.
- Lista de postos perde o que só tem o diesel aditivado, se outro posto mostrar o comum do mesmo tipo.
- O app de posto pode exigir um código para dar o preço promocional; o leitor não sabe disso.

## Veículo

O tipo (carro ou moto) sai da carroceria. O consumo fica por `FuelType`; o que falta fica ausente. `usage` nulo quer dizer informado à mão.

`VehicleStore` grava um por linha em `fuel_float_preferences`; `VehicleCodec` separa os campos por `|`, com texto em URL encoding. **A posição é contrato:** campo novo vai no fim, e os reservados ficam onde estão.

| Índice | Campo |
| --- | --- |
| 0 a 4 | id, nome, km/L na gasolina, no etanol e no diesel |
| 5 | Reservado, grava `true` |
| 6 a 8 | Marca, modelo, versão |
| 9 | Reservado, grava vazio |
| 10 | Carroceria: `hatch`, `sedan`, `suv`, `picape`, `perua`, `minivan`, `street`, `scooter`, `trail` |
| 11 | Caminho da foto |
| 12 | Tanque. Campo **ausente** herda o ajuste global antigo; vazio é "não informado" |
| 13, 14 | Tipo de uso (`city`, `mixed`, `road`) e cor |
| 15 a 18 | Cidade: gasolina e etanol. Estrada: gasolina e etanol |
| 19 | Motor. Ausente é flex; desconhecido deixa a linha ilegível |
| 20 | Lembrete de gasolina, em km |
| 21, 22 | Diesel na cidade e na estrada |

- Aceita qualquer linha com 6 campos ou mais. A ilegível é preservada ao regravar e aparece no log.
- `add` passa a usar o veículo novo; `update` não muda a seleção. Excluir o que está em uso escolhe o primeiro restante.
- Fotos: até 1.280 px, JPEG 85, em `filesDir/vehicle_images`. As ainda não salvas ficam em `pending/` (cadastro) e `staged/` (restauração). A foto antiga só é apagada depois de o cadastro ser gravado.
- Carro da tabela salvo antes de o app guardar cidade e estrada é completado pelo catálogo (`backfillRoutes`).

## Preferências

| Arquivo | Conteúdo |
| --- | --- |
| `fuel_float_preferences` | Veículos, o que está em uso, apps escolhidos e a marca de restauração inacabada |
| `tanquecerto_settings` | Ajustes, posição do botão, registro detalhado, pedido de ativação e lembrete dispensado de cada veículo |
| `tanquecerto_last_reading` | Última leitura: preços, cashback, hora, app e origem. Nunca o texto da tela |

Os nomes de arquivos e chaves não mudam: mudar perde os dados.

## Catálogo do Inmetro

`inmetro_veiculos.json`: 5.185 registros de carros flex, das edições de 2009 a 2026. Fonte, formato e correções: [inmetro-pbev-data.md](inmetro-pbev-data.md).

- Não traz tanque, carroceria nem cor. Nada é inventado: sem fonte, o registro sai, e a pessoa informa à mão.
- `CatalogParser` devolve os registros e os rejeitados. Um rejeitado falha em `CatalogFileTest` e na versão de desenvolvimento.
- `CatalogSearch` ignora acento, maiúsculas e hífen; cada palavra digitada precisa ser o começo de uma palavra do registro. Ordem: modelo exato, ano mais novo, versão. "vw" encontra Volkswagen.

## Histórico

Banco Room `tanquecerto_history`, versão 2, com `HistoryRepository` como única porta. Mudar uma tabela pede versão nova, migração e o esquema em `app/schemas/`; não há recriação automática, de propósito. Linha que não dá para ler é ignorada e preservada.

### Abastecimentos

Dinheiro em centavos, preço em milésimos, volume em mililitros. `Refuel` recusa o que não fecha. Limites: 500 L, R$ 10.000 e 1.999.999 km. `compared` guarda a outra opção e o rendimento **do dia**, para a economia não mudar quando o cadastro mudar.

- **Economia:** litros × (preço da outra opção ÷ rendimento relativo) − o que foi pago, sem o cashback. Sem o preço da outra, o abastecimento fica fora da conta, e a tela diz quantos entraram.
- **Mês:** o preço médio é o total líquido ÷ litros. A média do gráfico usa os meses fechados com registro dos últimos doze, sem o atual, e só com dois ou mais.
- **Hodômetro** que não combina com outro registro avisa, mas não impede: o painel pode ter sido trocado.

### Consumo medido

`RealConsumption` mede de um tanque cheio com km ao próximo. O trecho é descartado, pelo primeiro motivo que valer:

1. faltou registrar um abastecimento;
2. havia mais de um tipo no tanque, contando o que restava desde o cheio anterior;
3. o km não cresceu;
4. o resultado está fora da faixa do veículo;
5. está abaixo de 0,5 ou acima de 1,6 vez o esperado pelo cadastro, já com a mistura do posto.

O valor é a média dos últimos 5 trechos aceitos, ponderada pelos litros. Usá-lo no cadastro exige 2 trechos: o veículo deixa de seguir a tabela, e o consumo do outro combustível é gravado já corrigido pela mistura, para o resultado dele não mudar (`withMeasuredConsumption`).

Coluna "medido" da Garagem (`consumptionBlock`):

| Situação | Mostra |
| --- | --- |
| Pronto para usar | O valor em destaque e o botão de usar |
| Já é o do cadastro | O valor e "Já é o consumo do cadastro." |
| Um trecho só | O valor sem destaque e "Com mais um trecho, dá para usar no cadastro." |
| Nenhum trecho deste combustível, mas há de outro | "falta medir" |
| Nenhum trecho | A coluna some, e um texto explica como medir |
| Carregando, ou o banco falhou | A coluna some, sem mensagem: Gastos mostra o erro |

### Lembrete da gasolina

`GasolineReminder`: só em flex e desligado por padrão. Conta os km do último tanque cheio de gasolina até o último hodômetro **registrado**, não até hoje. O intervalo é o do manual, de 1.000 a 50.000 km (sugestão: 10.000). Sem dados para contar, o Início se cala. Dispensar vale até o próximo abastecimento ou até o intervalo mudar.

### Preços

São dois registros separados, com o mesmo prazo de **180 dias**:

| | Leituras (`price_readings`) | Comparações (`comparisons`, `comparison_prices`) |
| --- | --- | --- |
| Entra | Só preço lido da tela, já escolhido quando havia mais de um. Digitado não entra | Toda comparação: tela, digitada ou print |
| Serve para | "Esse preço está bom?" | Histórico de preços |

**"Esse preço está bom?"** (`PriceHistory.assess`) compara com as leituras do **mesmo app** e combustível dos últimos 90 dias; o app não diz de que posto é o preço. Exige 5 leituras em 3 dias diferentes. O mesmo preço no mesmo dia conta uma vez. Até 2% de diferença é "na média".

**Comparações** (`PriceComparison`):

- Guardam o preço da bomba dos combustíveis do motor, o cashback e o vencedor **do dia**. Corrigir o veículo depois não reescreve o passado. Sem vencedor em empate, estimativa e motor de um tipo só.
- **Repetição:** a mesma leitura (hora, origem, app e preços da bomba) atualiza o registro que já existe; pôr ou tirar o cashback não cria outro. Se a comparação mais recente for do mesmo dia, com a mesma origem, app, preços e cashback, também é ela que é atualizada.
- O cartão flutuante grava uma por sessão, ao fechar ou ao ler de novo, salvo se a última leitura tiver mudado em outra tela enquanto ele estava aberto.
- **Data futura:** aceita até um dia além de agora, para cobrir acerto de relógio ou de fuso. Mais que isso não conta como a mais recente, nem no gráfico, nem entra por backup.

**Tendência** (`PriceTrend`): um ponto por dia, o último, nos últimos 90 dias. A média é a dos pontos anteriores ao último, com 5 ou mais. Só com preço mais antigo, mostra o último com a data, sem conta.

**Prazo:** os vencidos são apagados ao gravar, ao restaurar, ao ligar o serviço e ao abrir o Início ou o Histórico. "Apagar preços guardados" limpa os dois registros; a última comparação, os veículos e os abastecimentos ficam.

## Backup

JSON sem senha (`domain/backup`, `data/backup`), versão 1, de dois tipos: tudo, ou um veículo sozinho.

- **Vai:** veículos, fotos, ajustes, apps escolhidos, abastecimentos, leituras e comparações. **Não vai:** a última comparação, o registro detalhado e o lembrete dispensado. O veículo compartilhado não leva foto, abastecimentos nem o id.
- Campo novo e opcional não muda a versão; campo obrigatório, valor novo de enum ou mudança de sentido, sim.
- **Exportar:** o arquivo é decodificado antes de gravar e conferido depois. O que ficou de fora é informado.
- **Ler:** o arquivo é tratado como hostil. Limites em `BackupLimits`: 24 MiB no total, 12 MiB de fotos e 2 MiB por foto na exportação, 200 veículos, 500.000 valores e 8 níveis. Nada é gravado antes de a pessoa confirmar.
- **Juntar** (padrão) mantém os ajustes e pergunta o que fazer com veículo diferente de mesmo id. **Substituir** deixa só o que está no arquivo. Em app vazio entra tudo. Preço vencido ou com data futura não entra.
- **Gravar** (`BackupImporter`): fotos à parte e histórico pendente (`filesDir/pending_history`), soma ao histórico, preferências com os veículos por último e, só então, apaga o antigo. Falhou antes da troca das preferências, tudo é desfeito. Se o processo morrer ao substituir, depois dela, `resumeInterrupted` termina no próximo início; por isso roda em `TanqueCertoApp.onCreate`, antes de qualquer uso do histórico. Se morrer entre o histórico e as preferências, os abastecimentos entram sem os veículos, e restaurar de novo acerta.
- Ajuste novo exige decisão: vai no backup, ou fica de fora com o motivo escrito em `SettingsStore.userSettings`.
- Fora do backup do app, o Android não copia nada: `allowBackup="false"` e `data_extraction_rules.xml`.
