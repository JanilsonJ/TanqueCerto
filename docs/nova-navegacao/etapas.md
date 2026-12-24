# Etapas

Seis etapas, nesta ordem. Cada uma termina com o app compilando, os testes passando e nada sem lugar: função que sai de uma tela entra na outra **no mesmo commit**.

Cada etapa tem dois commits: o do código, com a verificação passando, e o da validação no Android conectado, que marca os itens e leva as correções. É assim que uma sessão nova sabe onde parou.

## Antes de começar

- [x] Ler [README.md](README.md), [telas.md](telas.md) e [dados.md](dados.md) inteiros e abrir as imagens de [referencia/](referencia/).
- [x] Rodar a base e anotar o resultado: `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug`.
- [x] Conferir o aparelho com `adb devices`. Commits vão direto na `master`, sem `Co-Authored-By`; push, só a pedido.

## Etapa 1: barra, menu e Configurações

- [x] `Tab` com três abas; `FloatingTabBar` com largura igual, bloco que estica e cor que esmaece; `TabFit` simplificado, com `TabFitTest` refeito.
- [x] Troca de conteúdo com opacidade e escala.
- [x] `SettingsActivity` hospedando o `SettingsFragment`, que deixa de ser `TabScreen` e de procurar a `tabBar`.
- [x] Exportar backup extraído para uma classe usada pelo menu e por Configurações. Só quem está na frente confirma o resultado (`exporter.acknowledge()`).
- [x] Botão no cabeçalho das três abas e menu novo.
- [x] Garagem: "+" do cabeçalho vira "Adicionar carro ou moto", no fim da lista.
- [x] Textos que mandam ir "nas Configurações" ou à "aba" revistos: `strings_backup.xml`, `strings_onboarding.xml`, `strings_about.xml`, `README.md`.
- [x] `AppSnackbar` com o texto centralizado.

**Pronto quando:** os centros das abas estão à mesma distância; o menu sobrevive a girar e a trocar o tema; desligar o widget pelo menu passa pela explicação; exportar funciona pelos dois caminhos e avisa uma vez só; voltar de Configurações cai na aba de origem.

**Validada em 23/12/2026** no SM-N975F (Android 12), por cima da 3.0, sem perder dados. Visto na tela: centros das abas iguais; troca de aba em câmera lenta, sem animação e com toques rápidos; menu girando e trocando de tema; ligar o widget voltando para a tela de origem (Garagem e Configurações); desligar passando pela explicação; exportar pelo menu e por Configurações, com um aviso só; fonte em 200% em 360 dp.

**Não conferido:** TalkBack, 320 dp e janela dividida; aba "SETTINGS" salva por versão antiga (só a leitura do nome tem teste); widget parado; exportação que termina com o menu aberto; widget da tela inicial tocado com o menu aberto. Fica para a etapa 3: com Configurações (ou outra tela) por cima, o toque no widget da tela inicial não volta ao Início já aberto.

## Etapa 2: histórico de comparações

Tudo de [dados.md](dados.md), ainda sem tela.

- [x] `PriceComparison`, `ReadingSource` no domínio e as contas da tela, com testes.
- [x] Banco na versão 2, migração, esquema exportado e teste instrumentado da migração com dados.
- [x] Gravação pelas três origens, com a regra de repetição e a de enviar sem mudar nada.
- [x] "Apagar preços guardados", ainda em Configurações, limpando as duas tabelas.
- [x] Backup: codificar, decodificar, conferir, juntar, substituir e retomar interrompido.
- [x] Textos de privacidade. Nesta etapa, dizer que se apaga em Configurações.

**Pronto quando:** um banco da 3.0 abre com tudo que tinha; um backup da 3.0 ainda restaura; exportar e restaurar devolve as comparações iguais; cada recusa do decodificador tem teste.

**Validada em 23/12/2026** no SM-N975F (Android 12), por cima do banco 1, sem perder dados. Passaram no aparelho os testes de migração, repositório e ida e volta do backup (29). Visto pela tela e conferido no arquivo exportado: gravação digitada, de print e do cartão flutuante; três leituras iguais em uma linha; reenviar a gaveta sem mudar nada; substituir por um arquivo sem comparações e voltar ao completo, com exportação idêntica; restaurar um backup da 3.0; apagar limpando as duas tabelas. O cartão foi testado com um app de posto falso, e não com um app real.

**Não conferido:** Juntar no aparelho; restauração interrompida; cartão em tela dividida; Android 13 ou mais novo. No mesmo teste, o cartão não achou preços em uma página aberta no Chrome (o leitor não mudou nesta etapa).

**Limites conhecidos:** com o cartão aberto em tela dividida, pôr o cashback e depois digitar outros preços faz o cartão regravar a leitura dele sem o cashback. Corrigir um preço no cartão depois do cashback deixa duas linhas.

## Etapa 3: Início, Resultado e Histórico

- [x] `ResultActivity` com todos os casos de `Comparison`. O estado sai de `HomeState` para um próprio, com os testes de `HomeStateTest` que falam de resultado.
- [x] Início novo, com a grade, a gaveta do que falta e o estado sem veículo.
- [x] `CompareSheet` avisando quem a abriu; estimativa interna removida.
- [x] Print abrindo Resultado, inclusive o compartilhado. `MainActivity.compareIntent`, usado pelo widget da tela inicial, continua abrindo a gaveta.
- [x] `PriceHistoryActivity`, com gráfico, lista e apagar, que sai de Configurações. Textos de privacidade apontando para lá.
- [x] "Custo de viagem" e "Gasto por mês" saem de Gastos.
- [x] `backup_replace_hint` diz que a última leitura "continua no Início": corrigir.
- [x] Remover o que sobrou do Início antigo: layout, strings, drawables e dimensões.

**Pronto quando:** nenhum preço aparece no Início; os seis atalhos funcionam sem veículo, sem preço e sem consumo; compartilhar um print de outro app leva a Resultado, e voltar leva ao Início; o exemplo de [dados.md](dados.md#contas-da-tela) sai igual na tela; a grade não corta palavra em 360 dp com fonte em 200%.

**Validado no SM-N975F (Android 12) em 23/12/2026.** Conferido: Início sem preço; os seis atalhos com veículo, sem preço e sem consumo (os dois últimos numa cópia do app com outro identificador, apagada depois); depois de digitar, abre o atalho pedido; sem veículo; primeiro uso; Resultado com e sem veículo; print compartilhado pela Galeria; gráfico igual ao exemplo de `dados.md`; apagar; juntar e substituir backup; widget da tela inicial com o app fechado, com Viagem e com Configurações na frente (disparado por um APK temporário, sem widget colocado no lançador); 360 e 320 dp com fonte em 200%, paisagem e tema claro. **Não conferido:** toque em um widget realmente colocado na tela inicial, TalkBack, janela dividida, widget ligado no Início e Android 13 ou mais novo.

## Etapa 4: Garagem

- [x] Consumo real vindo de Gastos, com a tabela, "Usar o consumo medido" e "Trechos fora da conta".
- [x] Último km e última data. A tela passa a observar os abastecimentos do veículo em uso.
- [x] Cena noturna e etiqueta sobre a cena.
- [x] Classes de consumo movidas para `ui/garage`, com os testes de `ConsumptionStateTest`.

**Pronto quando:** cada linha da tabela da [coluna "medido"](telas.md#garagem) foi vista ou tem teste; carro preto e verde se destacam na cena escura; trocar de veículo não mostra o consumo do anterior.

**Validado no SM-N975F (Android 12) em 23/12/2026.** Conferido com quatro veículos de exemplo: tabela com "medido" e "falta medir", "Usar o consumo medido" com a média e os trechos, "Já é o consumo do cadastro", "Trechos fora da conta", último km e data, carro preto e verde na cena escura, moto, troca de veículo sem sobra do anterior, 360 e 320 dp com fonte em 200%, tema claro, paisagem e Gastos sem o consumo. "Só um trecho" tem teste, não foi visto. **Não conferido:** TalkBack, foto de veículo sob a etiqueta e Android 13 ou mais novo.

## Etapa 5: Gastos

- [x] A 320 dp com fonte em 200%, o título do estado vazio de Gastos parte "abastecimento" no meio (visto na validação da etapa 3).
- [x] Filtro em botões, cartão do mês, gráfico, divisão por combustível e lista.
- [x] `ExpensesState` com a série de meses, a média e a divisão, com testes. `older` e `newer` saem.
- [x] `changeText` com a frase nova do mês em curso.
- [x] Skeleton refeito no formato novo.

**Pronto quando:** com 14 meses de registro, dá para chegar ao mais antigo; mês sem registro no meio não quebra a média nem o toque; as porcentagens somam 100; filtrar um veículo refaz total, gráfico, média e divisão; excluir com Desfazer e editar levam ao mês certo, como hoje.

**Validado no SM-N975F (Android 12) em 23/12/2026.** Conferido com 29 abastecimentos de exemplo em 14 meses: rolagem até o mês mais antigo, mês sem registro, três combustíveis somando 100%, filtro, excluir com Desfazer, abrir a edição, rotação, 360 e 320 dp com fonte em 200%, tema claro e vazio. **Não conferido:** TalkBack, skeleton, erro, árabe ou hebraico e Android 13 ou mais novo. O total do mês a 320 dp foi visto antes do último ajuste da conta de letra; rever na validação final.

## Etapa 6: fechamento

- [x] Revisão em todas as telas mudadas: dois temas, fonte em 200%, paisagem, 320 dp, animações desligadas e rotação.
- [x] Busca por sobras: strings, layouts, cores, ícones e classes sem uso. Lint sem aviso novo.
- [x] Validação completa no Android conectado, passando por todas as telas novas de uma vez, e não só pelas da última etapa.
- [ ] `CLAUDE.md`, `AGENTS.md` e `README.md` descrevendo o app novo.
- [ ] Número da versão, **só com o usuário confirmando**.
- [ ] [Limpeza dos documentos](#limpeza-dos-documentos), por último e em um commit só dela.

**Validado no SM-N975F (Android 12) em 23/12/2026.** Três revisões de leitura, por área, e as correções delas. No aparelho: telas principais, Resultado, Histórico (apagar e reenviar), Configurações, Sobre, 320 dp com fonte em 200%, tema claro, paisagem, animações desligadas, fechamento de gaveta por pedido de fora e 48 testes instrumentados. **Não conferido:** TalkBack, Android 13 ou mais novo, janela dividida, árabe ou hebraico, leitura em app de posto, toque no widget da tela inicial com as últimas correções, print compartilhado com gaveta aberta e o aviso passageiro com fonte por volta de 150%.

### Limpeza dos documentos

O usuário autorizou apagar o que não for mais necessário. Só depois de todas as etapas validadas no aparelho e sem defeito aberto. **Primeiro levar o que ainda vale, depois apagar:**

| Sai | O que ainda vale, e para onde vai |
| --- | --- |
| `docs/nova-navegacao/` | Regras de tela, movimento e histórico, para `docs/design-system.md` (novo, curto) e `CLAUDE.md` |
| `docs/redesign/` | Cores, componentes e UX em vigor, para `docs/design-system.md`. Regras do leitor, limites conhecidos, cálculo e mistura da gasolina, para `docs/dominio-e-leitor.md` (novo). Estados do cartão, para `docs/overlay-maintenance.md` |
| `docs/plano-evolucao.md` | A lista "Não conferido", para `docs/evolucao.md`, sem o que já tiver sido conferido |

- **Ficam:** `README.md`, `AGENTS.md`, `CLAUDE.md`, `docs/evolucao.md`, `docs/assinatura.md`, `docs/overlay-maintenance.md`, `docs/inmetro-pbev-data.md` e `docs/colecao-de-telas.md`.
- Pendência que ainda dependa do usuário vai para `docs/evolucao.md`; não some com a pasta.
- Corrigir quem aponta para o que saiu: `CLAUDE.md`, `docs/evolucao.md` e os comentários de `ScreenParser.kt`, `WidgetState.kt` e `WidgetStateTest.kt`. Buscar por `docs/redesign`, `nova-navegacao` e `plano-evolucao` no repositório inteiro: não pode sobrar nenhum.
- Rodar a verificação depois, porque há arquivo de código alterado. O histórico do Git guarda o que foi apagado.

## Verificação de cada etapa

1. Ler o diff inteiro como se fosse de outra pessoa.
2. `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug`, em um comando só: rodam em paralelo.
3. Instalar por cima (`adb install -r`), sem desinstalar, e comparar com as imagens.
4. Testes de banco no aparelho: `adb install` e `adb shell am instrument`, como no `CLAUDE.md`. `connectedDebugAndroidTest` pode desinstalar o app e apagar os dados.
5. Relatar o que foi feito, o que foi testado **e o que não foi**.

No aparelho: usar o Android conectado, nunca o emulador. Conferir com `adb devices` qual é: o de teste, em 23/12/2026, era um Galaxy Note 10+ (SM-N975F), sem conta Google, onde se pode gravar dados. Em outro celular, não apagar nem sobrescrever nada. Mesmo no de teste, exportar um backup pelo app antes de juntar dados de exemplo e restaurá-lo no fim. O backup não cobre a última leitura.

## Armadilhas

| Armadilha | Consequência | Como evitar |
| --- | --- | --- |
| `startOffset` na animação de quem entra | O atraso não aplica o valor inicial: a aba nova pisca inteira por 90 ms | Um animador de 300 ms com quadros-chave, parado em zero até 30% |
| Animar só `alpha` do fragment oculto | Escala presa em 0,97 se a animação for interrompida | Devolver escala e opacidade a 1 ao terminar e ao cancelar |
| Fragment "SETTINGS" ou aba salva de versão antiga | Quebra ao abrir pelos recentes | Ler a aba por nome, com Início como reserva |
| Trocar o tema recria a tela | Menu some ou o lançador do backup se perde | Menu como `DialogFragment`; lançador registrado antes do `onStart` |
| Duas telas observando o exportador | Aviso repetido, ou engolido pela tela de trás | Só confirmar com a tela em primeiro plano |
| Clicar duas vezes em um atalho | Duas telas abertas | A mesma trava que já existe em `openingRefuel` |
| Print compartilhado roda na tarefa do outro app | Resultado abre no app errado, ou voltar sai do TanqueCerto | Manter as marcas de hoje em `finishWith` e montar Início → Resultado |
| `values-night/colors_car.xml` | `VehicleShapesTest` lê as cores do arquivo de `values/` | Criar no escuro só as sete cores `car_scene_*` e corrigir o comentário que diz que elas são iguais nos dois temas |
| Gráfico que rola para o lado dentro da tela que rola para baixo | Gesto preso ou aba que não rola | Conferir no aparelho os dois sentidos |
| Comparação gravada a cada mudança no cartão | Dezenas de linhas de uma leitura só | Gravar só no fim da sessão |
| `price_readings` recebendo digitados | "Esse preço está bom?" passa a mentir | Não mexer em `savePriceReadings` nem em `pricesFromScreen` |

## Se algo não couber

Dúvida técnica: resolver com a documentação oficial. Decisão de produto que estes documentos não cobrem, ou medida que não funcione no aparelho: perguntar ou avisar, sem mudar em silêncio.
