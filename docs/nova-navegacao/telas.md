# Telas

Textos entre aspas são os finais. Medidas em dp, texto em sp. Usar os estilos de `type.xml`, os componentes de `ui/common` e as cores do tema; criar só o que está marcado como **novo**.

```text
Barra flutuante
├── Início
│   ├── Trocar de carro (gaveta, sem mudança)
│   ├── Digitar preços (gaveta) ─┐
│   ├── Ler um print ────────────┴─→ Resultado
│   │                                 ├── Como calculei (gaveta)
│   │                                 ├── Abasteci → registro de abastecimento
│   │                                 └── Mudar os preços (gaveta)
│   ├── Registrar abastecimento
│   ├── Histórico de preços → Apagar preços guardados (gaveta)
│   ├── Custo de viagem
│   ├── Quanto rodo, Gasto por mês, Vale o desvio? (gavetas)
│   └── Widget → Onde ele aparece, ou ativação
├── Gastos → registrar ou editar abastecimento
└── Garagem → usar o consumo medido, opções, cadastro

Cabeçalho das três abas → menu → Configurações
```

## O que muda nas regras atuais

| Regra em `docs/redesign/` | Passa a ser |
| --- | --- |
| Quatro abas, largura conforme o nome | Três abas, largura igual |
| Bloco da aba desliza em 200 ms; conteúdo esmaece em 150 ms | Ver [movimento](#movimento) |
| Só voltar e ações raras no alto | O botão do menu também fica no alto: são ações raras |
| O Início mostra a última comparação | O Início não mostra preço nenhum |
| A comparação digitada sem carro responde na própria gaveta | Responde em Resultado, como as outras |
| Só preço lido da tela entra no histórico | Toda comparação entra. A média "esse preço está bom?" continua só com os lidos. Ver [dados.md](dados.md) |

## Barra de abas

Imagem: `Barra`. Continua sendo a `FloatingTabBar`.

- Três abas: Início, Gastos, Garagem. `Tab.SETTINGS` sai.
- Cada aba ocupa um terço da largura útil (`layout_width="0dp"`, peso 1). Hoje os centros ficam a 75, 85 e 105 dp; passam a ficar à mesma distância.
- Altura, raio, margem, cores, fonte e degradê não mudam.
- `TabFit` só precisa garantir que o maior nome caiba em um terço: primeiro cede o respiro, depois a letra. Ainda é necessário em janela dividida.
- `MainActivity` lê a aba salva com `Tab.valueOf`, que quebra se vier "SETTINGS". Ler por nome e cair em Início.

### Movimento

Vale para a troca de aba. Com as animações desligadas no Android, tudo muda direto.

| Parte | Duração | Curva (`PathInterpolator`) |
| --- | --- | --- |
| Borda do bloco do lado do destino | 200 ms | 0.2, 0, 0, 1 |
| Borda do lado de origem | 380 ms | 0.3, 0, 0.1, 1 |
| Cor de ícone e nome | 180 ms, a partir de 40 ms | linear |
| Conteúdo que sai: opacidade 1 → 0 | 90 ms | linear |
| Conteúdo que entra: opacidade 0 → 1 | 210 ms, a partir de 90 ms | 0, 0, 0.2, 1 |
| Conteúdo que entra: escala 0,97 → 1 | 210 ms, a partir de 90 ms | 0, 0, 0.2, 1 |

- O bloco **estica** porque a frente chega antes. Indo para a direita, a frente é a borda direita; para a esquerda, a esquerda.
- Tocar em outra aba no meio da animação parte de onde o bloco está.
- O conteúdo não desliza para os lados.
- Nenhum toque espera a animação.

## Cabeçalho e menu

Imagem: `Atalhos`.

**Botão:** 48 × 48, circular, fundo `surface`, ícone `ic_settings`, à direita nas três abas. Leitor de tela: "Atalhos e configurações". No Início, a marca passa a 40 dp e o nome a 24 sp.

**Menu (novo):** cartão de 318 dp, raio 28, `surface`, borda de 1 dp `outline`, a 16 dp da direita e logo abaixo do botão, sobre o fundo escurecido (`scrim`). Em tela estreita, largura da tela menos 32 dp. Se não couber na altura, rola.

| Item | Comportamento |
| --- | --- |
| "Widget", com chave. Apoio: "Desligue se o banco não abrir"; desligado, "Ligue para comparar no app do posto"; parado, "Parou. Toque para religar." | A regra atual da chave: mostra o estado real e nunca finge. Desligar abre `WidgetOffSheet`; ligar abre a ativação |
| Tema: "Sistema", "Claro", "Escuro", com ícone | Muda na hora. O menu continua aberto |
| "Onde o widget aparece" | Abre `AppsActivity` |
| "Exportar backup" | Escolher onde gravar, como em Configurações. O resultado aparece na aba |
| "Todas as configurações" | Abre Configurações |

- Fora o tema, tocar em um item fecha o menu antes de abrir o destino.
- Abre em 240 ms: escala de 0,86 a 1 a partir do canto superior direito (curva 0.2, 0, 0, 1) e opacidade em 120 ms. Fecha em 140 ms.
- Fecha com toque fora e com voltar. Sobrevive à rotação e à troca de tema, que recria a tela.
- É uma janela com título de painel "Atalhos e configurações". O foco entra nela e volta ao botão.

## Início

Imagens: `Inicio`, `Inicio-Claro`, `Widget-Desligado`, `Primeiro-Uso`.

De cima para baixo, com 12 dp entre os blocos:

1. **Cabeçalho.**
2. **Aviso de widget parado**, quando for o caso (`NoticeView`, como hoje).
3. **Seletor de carro.** Abre a mesma gaveta. O apoio passa a dizer o que decide a compra:
   - flex com consumo: "Etanol compensa até 73,1%";
   - motor de um tipo só: "Gasolina: 35 km/L" (`home_single_fuel_consumption`);
   - consumo faltando: o texto atual de `missingConsumptionTitle`.
4. **Comparar**, no bloco `winner`, raio 24, padding 18:
   - flex: "Etanol ou gasolina?" e "Compare pelo consumo do HB20X 1.6";
   - um tipo só: "Quanto custa rodar?" e "Veja o custo por km do CG 160";
   - "Digitar preços" (cheio, `onWinner` com texto `winner`) e "Ler um print" (contorno). Não cabendo lado a lado, ficam empilhados (`EqualColumnsLayout`).
5. **Lembrete da gasolina**, quando venceu e está ligado. Mesmo cartão de hoje. Não aparece nas imagens.
6. **Atalhos (novo):** grade de 3 colunas, espaço de 8, ladrilho `surface` com raio 20 e altura mínima de 118. Ícone de 24 em quadrado de 46, raio 15, `brandSoft`. Nome centralizado, 13,5 sp, peso 700.

| Atalho | Ícone | Abre | Precisa de |
| --- | --- | --- | --- |
| "Registrar abastecimento" | `ic_pump` | `RefuelActivity`, sem preços | veículo |
| "Histórico de preços" | `ic_chart` | [Histórico](#histórico-de-preços) | nada |
| "Custo de viagem" | `ic_route` | `TripActivity` | veículo |
| "Quanto rodo" | `ic_gauge` | `BudgetSheet` | veículo e preço que sirva a ele |
| "Gasto por mês" | `ic_calendar` | `MonthlySheet` | veículo e preço que sirva a ele |
| "Vale o desvio?" | `ic_detour` | `DetourSheet` | veículo, preço e consumo |

7. **Widget:** cartão de 64 dp.
   - Ligado: "Widget ligado", "Aparece em Rede Avenida e mais 1" e seta. Abre `AppsActivity`.
   - Desligado: "Widget desligado", "Compare no app do posto" e botão "Ligar", que abre a ativação.
   - Parado: o cartão some; o aviso do alto faz o papel.
   - A chave sai daqui e vai para o menu.

**Nenhum preço aparece no Início.** O resultado, a origem dos preços e a linha "esse preço está bom?" mudam para Resultado.

### Quando falta algo

Os seis atalhos aparecem sempre; nenhum some nem fica cinza. Se faltar o que ele precisa, abre uma gaveta curta **(nova, uma só para todos)** com o nome do atalho, uma frase e a ação que resolve:

| Falta | Frase | Botão |
| --- | --- | --- |
| Veículo | "Cadastre um carro ou uma moto para fazer esta conta." | "Cadastrar carro ou moto" |
| Preço | "Digite os preços do posto para fazer esta conta." | "Digitar preços" |
| Consumo | "Informe o consumo do veículo para fazer esta conta." | "Informar consumo" |

Depois de "Digitar preços", o app abre o atalho que a pessoa queria, e não Resultado. Decidir o que falta é uma função pura e testada.

### Grade com fonte grande

A largura mínima do ladrilho é a da **palavra mais larga** dos nomes mais o respiro. Se três não couberem, duas colunas; se duas não couberem, uma. Palavra nunca é cortada nem hifenizada. Ladrilhos da mesma linha têm a mesma altura.

### Sem veículo

Imagem: `Primeiro-Uso`. Vale sempre que não há veículo, com ou sem preço guardado. Não há seletor nem grade.

1. "Comece pelo seu veículo", "Consumo pela tabela do Inmetro" e "Cadastrar carro ou moto".
2. "Etanol ou gasolina?", "Sem veículo, a conta é uma estimativa" e "Só comparar preços".
3. "Histórico de preços", em uma linha com seta, se houver uma última leitura ou algum preço guardado no histórico (comparação ou leitura da tela). Um backup restaurado traz o histórico sem a última leitura. A linha some quando não há nenhum dos dois.
4. Cartão do widget.

## Digitar preços

Imagem: `Comparar`. A `CompareSheet` atual, com cashback, erros e teclado como hoje. Muda:

- Título "Comparar preços" e botão "Ver a melhor opção" (ou "Ver o custo por km") continuam.
- Vem com os últimos preços, e o apoio diz de quando são, pelo `originText`.
- **Enviar abre Resultado**, com ou sem veículo. A estimativa dentro da gaveta sai, com o código dela (`estimateShown`, `showEstimate`, `hideEstimate`, `registerCar`).
- Quem abriu a gaveta decide o que vem depois: o Início e o Histórico abrem Resultado, Resultado só se redesenha e um atalho abre a conta dele. A gaveta apenas avisa que terminou.

## Resultado

Imagem: `Resultado`. **Nova** `ResultActivity`, em `ui/result/`, com cabeçalho interno e sem barra de abas. Recebe o que hoje o `HomeFragment` desenha de `HomeBody.Comparing`, com as mesmas regras: vencedor, empate, um tipo só, estimativa, preço faltando e consumo faltando.

1. Bloco principal. Com vencedor, `winner`; nos outros casos, o visual de hoje.
2. Lista dos demais combustíveis (`view_fuel_row`), com custo por km e "+ R$ 21,61/tanque". A imagem não mostra o valor por tanque, mas ele fica.
3. "Esse preço está bom?", quando couber.
4. "Preços digitados hoje, às 8h42." (`originText`).
5. "Como calculei", com seta.
6. No rodapé, ao alcance do polegar: o próximo passo no botão cheio ("Abasteci", ou o que falta para haver resultado), "Mudar os preços" e "Esta comparação foi guardada no histórico de preços.", só quando for verdade.

Quando o conteúdo não cabe na altura, o rodapé rola junto; não fica fixo por cima.

**Quem chega aqui:** a gaveta de preços, o print (também o compartilhado por outro app) e o "Mudar os preços". Voltar leva ao Início. Vindo de outro app, a pilha precisa ser Início → Resultado, na tarefa do TanqueCerto.

A tela lê a última leitura e observa carro, ajustes e histórico. Trocar de carro ou corrigir preço a atualiza.

## Histórico de preços

Imagem: `Historico`. **Nova** `PriceHistoryActivity`, em `ui/history/`. Dados e contas em [dados.md](dados.md#contas-da-tela).

1. Cabeçalho interno com a lixeira, que abre "Apagar preços guardados?". Sem nada guardado, a lixeira some.
2. Seletor de combustível, com os do motor em uso (dois ou três). Sem veículo, etanol, comum e aditivada. Escolhido, sobrevive à rotação.
3. Cartão do combustível:
   - "Último preço, hoje" e o valor em 32 sp;
   - etiqueta "4% abaixo da média" (`successSoft`), "Na média" ou "4% acima da média" (`surfaceAlt`; preço alto não é erro, então nada de vermelho);
   - gráfico de linha dos últimos 90 dias, com a média tracejada e o último ponto marcado;
   - "média", "menor" e "maior".
4. "Comparações", da mais nova para a mais antiga: "Hoje, 8h42", "Ontem, 18h10" ou "13 dez" ("13 dez 2025" se for de outro ano). Abaixo, o nome do app, "Digitado" ou "Print". À direita, letra e preço de cada combustível, com fundo `brandSoft` no que venceu. As linhas não são tocáveis.
5. "Os preços ficam só neste celular, por até 180 dias."

- **Três preços ou fonte grande:** os preços descem para a linha de baixo.
- **Poucos dados:** com menos de dois dias diferentes, no lugar do gráfico, "O gráfico aparece com preços de dois dias diferentes."
- **Combustível sem preço:** "Nenhum preço de gasolina aditivada guardado." no cartão; a lista continua.
- **Vazio:** `EmptyStateView`, "Nenhum preço guardado", "Compare preços ou leia a tela do app do posto, e eles aparecem aqui." e "Digitar preços".
- **Carregando e erro:** `SkeletonController`, como em Gastos. Erro: "Não foi possível abrir o histórico" e "Tentar de novo".
- **Gráfico:** view própria desenhada em `Canvas`, sem biblioteca. Linha de 2,5 `brand`, grade de 1 `outline`, média tracejada `outlineStrong`, ponto de 6 de raio com anel de 2 da cor do cartão. Eixo à direita, com três a cinco valores redondos; não precisa começar em zero. Meses embaixo. O leitor de tela recebe um resumo ("Etanol nos últimos 90 dias: de R$ 4,29 a R$ 4,09, média de R$ 4,28"), e a lista traz os valores.
- A lista pode ter mais de cem linhas: `RecyclerView`, com o gráfico como primeiro item.

## Gastos

Imagens: `Gastos`, `Gastos-Claro`. Só dinheiro: o consumo real vai para a Garagem e as calculadoras, para o Início.

1. **Cabeçalho** com o botão do menu.
2. **Filtro por veículo**, só com registros de mais de um: "Todos" e um botão por veículo, em linha que rola para o lado. Substitui o campo "Mostrando". Veículo excluído continua com `expenses_gone_car`.
3. **Cartão do mês:**
   - Título: "Dezembro, até agora" no mês em curso; "Novembro de 2026" nos outros.
   - Total líquido em 38 sp, peso 800, algarismos de largura fixa.
   - Comparação: no mês em curso, "Novembro fechou em R$ 466,98", **sem porcentagem nem "a mais"**. Mês fechado: "R$ 23,30 a menos que em outubro". Sem registro no mês anterior, a linha some.
   - Gráfico de barras, abaixo.
   - "105,3 L abastecidos", "R$ 4,66 preço médio" e "R$ 38,27 economia". O preço médio é o total líquido dividido pelos litros, para bater com o que está no cartão.
   - Com cashback no mês: "R$ 12,30 de cashback já descontados."
   - Economia: gasto a mais vira "a mais estimado"; sem dado, a coluna some e fica o aviso atual de `savingsNote`. Se só parte dos abastecimentos entrou na conta, o aviso também aparece.
   - "Distância registrada" sai: pode não cobrir o mês inteiro, e confunde ao lado de litros.
4. **"Por combustível"**, só com dois ou mais no mês: barra de 12 de altura dividida na proporção do gasto, com 2 de vão, e uma linha por combustível com letra, nome, porcentagem e valor. As porcentagens somam 100. Os pedaços levam contorno de 1 dp `outlineStrong` no tema escuro, onde aditivada, diesel e S10 têm menos de 3:1 de contraste com o cartão.
5. **"3 abastecimentos"** e, na mesma linha, "Registrar" (`brand`, com "+").
6. **Lista** do mês: "21 dez · 36,8 L a R$ 4,09". Com "Todos", o nome do veículo entra. Tocar edita, como hoje. "Tanque cheio" e hora saem da linha e ficam no registro; "com cashback" continua.

Vazio, carregando e erro continuam como hoje. No vazio, o cabeçalho e o filtro seguem as mesmas regras.

### Gráfico de meses

- Uma coluna por mês, do primeiro com registro até o atual. Cabem seis na largura; havendo mais, rola para o lado e abre no fim. As setas de mês **saem**, então os meses antigos dependem dessa rolagem.
- Barra de 30 de largura, cantos de 8 em cima e 3 embaixo, até 104 de altura. O topo da escala é o maior mês mais 15%.
- Mês escolhido em `brand`, nome em `textPrimary` e peso 800. Os outros em `chart_bar` **(cor nova, em `tokens.json`)**.
- Tocar na coluna inteira, não só na barra, mostra o mês. Mês sem registro fica sem barra e não é tocável.
- Média tracejada, "média R$ 483": meses fechados com registro, dos últimos doze, sem o atual. Só com dois ou mais. Segue o filtro de veículo.
- Cada coluna é uma view de verdade, lida como "Novembro de 2026, R$ 466,98" e com estado de selecionada.
- Trocar de mês não anima os números.

## Garagem

Imagens: `Garagem`, `Garagem-Clara`. A estrutura fica.

1. **Cabeçalho** com o botão do menu, no lugar do "+".
2. **Veículo em uso:**
   - A cena, com a etiqueta "Em uso" (com sinal de certo) por cima, no canto superior esquerdo.
   - No tema escuro, a cena usa as cores noturnas de `tokens.json`, em `values-night/colors_car.xml`. A foto não muda.
   - Nome, ficha e ⋮, como hoje.
   - **Consumo em km/L**, uma linha por tipo de combustível, com as colunas "cadastro" e "medido".
   - "73,1% limite do etanol" (só flex), "43.653 km último km" e "21 dez abastecido". Os dois últimos vêm dos abastecimentos e somem sem registro.
3. **"Outros veículos"**, como hoje.
4. **"Adicionar carro ou moto"**, botão de contorno no fim da lista.

**Coluna "medido"**, com as regras de `carConsumption`, que não mudam:

| Situação | Mostra |
| --- | --- |
| Pronto para usar | O valor em destaque |
| Já é o do cadastro | O valor e, embaixo, "Já é o consumo do cadastro." |
| Só um trecho | O valor sem destaque e, embaixo, "Com mais um trecho, dá para usar no cadastro." |
| Nenhum trecho deste combustível | "falta medir" |
| Nenhum trecho de nenhum | A coluna some; embaixo, o texto atual de `consumption_empty` |
| Carregando ou o banco falhou | A coluna some, sem mensagem: Gastos já mostra o erro |

- **"Usar o consumo medido"** abre a `UseConsumptionSheet` atual. Com dois combustíveis prontos, um botão para cada: "Usar o medido do etanol" e "Usar o medido da gasolina".
- A gaveta diz de onde veio o número: "Média de 3 trechos entre tanques cheios, 1.240 km.". A tabela não repete.
- **"Trechos fora da conta"** continua, como linha com seta no fim do bloco, quando houver algum.
- O consumo medido aparece só para o veículo em uso. Para ver o de outro, toca-se em "Usar".
- Atenção: "cadastro" é o valor da tabela, e o medido vem do combustível do posto, que tem mais etanol. Uma gasolina medida um pouco abaixo da cadastrada é esperada. A comparação que decide se o trecho vale já desconta isso (`pumpKmPerLiter`).

Garagem vazia não muda, fora o botão do menu.

## Configurações

Imagem: `Configuracoes`. **Nova** `SettingsActivity`, com cabeçalho interno, que hospeda o conteúdo do `SettingsFragment`. Sem barra de abas.

| Seção | Itens |
| --- | --- |
| "Widget" | "Widget", com "Ligado" ou "Desligado"; "Onde ele aparece"; "Fechar sozinho"; "Banco não abre?", com "Como desligar e religar" |
| "Comparação" | "Avisar quando a aditivada valer" |
| "Aparência" | Tema, igual ao do menu |
| "Seus dados" | "Exportar backup", "Veículos, abastecimentos e ajustes"; "Restaurar", "De um arquivo do TanqueCerto" |
| "Ajuda" | "Sobre e privacidade" |

"Apagar preços guardados" sai daqui e fica no Histórico. A ajuda do banco sobe para junto do widget, que é onde o problema acontece.

## Aviso passageiro

O texto de uma linha fica acima do centro (visto no aparelho em "Arquivo gravado e conferido"). Provável causa, **a confirmar**: `AppSnackbar` aumenta a altura mínima da barra, mas o conteúdo dela continua com a altura própria, preso ao topo. Corrigir no componente. Nas telas sem barra de abas, o aviso não usa `above`.

## Acessibilidade

- Alvo mínimo de 48. Nas imagens, os botões do filtro e o "Registrar" têm 44: usar 48.
- Ladrilho é lido como botão, com o nome inteiro. Títulos de seção são cabeçalhos.
- Preço vencedor na lista do Histórico é dito ("Etanol, R$ 4,09, melhor opção"), não só colorido.
- Conferir 320 dp de largura, 360 dp com fonte em 200% e paisagem em todas as telas novas.
