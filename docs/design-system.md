# Design system

Como as telas do app são hoje. Os valores valem o que está em `app/src/main/res/values/`; se este texto divergir, corrija o texto.

- Regras de cálculo, leitura e armazenamento: [dominio-e-leitor.md](dominio-e-leitor.md).
- Cartão e botão flutuantes: [overlay-maintenance.md](overlay-maintenance.md).

## Cores

`colors.xml` e `values-night/colors.xml`. Nos layouts, usar o atributo do tema, nunca o hexadecimal.

| Cor | Claro | Escuro | Uso |
| --- | --- | --- | --- |
| `background` | F2F5F4 | 0C1416 | Fundo da tela |
| `surface` | FFFFFF | 162124 | Cartão, gaveta, menu |
| `surface_alt` | E6EDEC | 223034 | Trilho do seletor, etiqueta neutra, skeleton |
| `text_primary` | 10201F | EAF1F1 | Texto |
| `text_secondary` | 526367 | A3B4B7 | Texto de apoio |
| `outline` | D5DEDD | 2D3C40 | Divisória e borda decorativa |
| `outline_strong` | 75868A | 6B7F84 | Borda que carrega significado (campo, média do gráfico) |
| `brand`, `on_brand` | 0B5563, FFFFFF | 86D3E0, 00343D | Ação principal, aba atual |
| `brand_soft`, `on_brand_soft` | D2E8EB, 083F4A | 154550, CBECF1 | Botão secundário, preço que venceu |
| `winner`, `on_winner`, `on_winner_soft` | 0B5563, FFFFFF, CFE5E8 | 86D3E0, 00282F, 0A3F49 | Bloco da resposta |
| `attention` | FFC845 | FFC845 | Ponto do botão flutuante sem veículo |
| `warning`, `on_warning` | FFEFD2, 6E3E00 | 41300F, FFDFA3 | Aviso com ação |
| `error`, `error_soft`, `on_error` | B3261E, FBE3E1, FFFFFF | FFB4AB, 4A1C19, 5B0F0A | Erro e exclusão |
| `success`, `success_soft` | 17693B, D9F0E1 | 93DBAF, 163D27 | Etiqueta de situação boa |
| `chart_bar` | 5F909A | 4F7F8B | Mês não escolhido em Gastos |
| `scrim` | 061012 a 52% | igual | Fundo atrás do menu |

Papéis do Material: `brand` é `colorPrimary`; `brand_soft`, `colorPrimaryContainer`; `surface_alt`, `colorSurfaceVariant`; `outline_strong`, `colorOutline`; `outline`, `colorOutlineVariant`. Vencedor, atenção, aviso e sucesso têm atributos próprios (`attrs_theme.xml`).

**Combustíveis**, iguais nos dois temas, com texto branco e sempre com a letra ou o nome: etanol `E` 1B7F47, comum `C` B94F07, aditivada `A` 2A4FB5, diesel `D` 5B6470, diesel S10 `S10` 8A3FA8. No cartão escuro, aditivada, diesel e S10 têm menos de 3:1 de contraste; por isso a barra dividida de Gastos ganha contorno `outline_strong` nesse tema.

**Desenho do veículo:** `colors_car.xml`. No tema escuro só mudam as sete cores `car_scene_*`; a lataria é a mesma. O carro preto usa vidro `car_glass_on_black`, senão a janela some.

## Tipografia

Figtree, embutida no APK. Estilos `TextAppearance.TanqueCerto.*`, em `type.xml`:

| Estilo | Tamanho, peso | Uso |
| --- | --- | --- |
| `Display` | 34, 800 | Número principal |
| `Title` | 28, 800 | Título de aba |
| `CardTitle` | 25, 800 | Título de cartão grande |
| `WidgetTitle` | 22, 800 | Título do cartão flutuante |
| `Heading` | 21, 800 | Título de gaveta |
| `ScreenTitle`, `Price` | 20, 800 | Título de tela interna, preço |
| `Input` | 17, 700 | Texto do campo |
| `Body`, `Body.Item` | 16, 500 e 700 | Texto e título de linha |
| `Support` | 15, 500 | Apoio |
| `Caption`, `Caption.Label` | 14, 500 e 700 | Legenda, rótulo de campo |
| `Small`, `Small.Tag` | 13, 500 e 700 | Etiqueta |

- Nada abaixo de 13 sp. Preço e valor usam algarismos de largura fixa (`tnum`).
- Tamanhos próprios de uma tela ficam no arquivo dela: total de Gastos em 38 sp, último preço do Histórico em 32 sp, nome do atalho em 13,5 sp.
- A altura de linha vai nos dois atributos, `lineHeight` e `android:lineHeight`. No Android 8 o peso máximo é 700.

### Nenhuma palavra nem número parte

Com fonte em 200% ou tela estreita, uma palavra ou um valor nunca é cortado, hifenizado nem dividido em duas linhas.

1. O texto quebra **entre** palavras, e o que estava ao lado desce para a linha de baixo.
2. Se a palavra mais larga ainda não couber, a letra diminui até caber, sempre partindo do tamanho do desenho.

Quem faz isso:

- `FittingTextView`: o texto que diminui sozinho. Também é o caso em `HeaderView`, `EmptyStateView` e no texto principal de `TrailingValueLayout` com `keepWords`, por `fitWords` (`WordsWidth.kt`).
- `EqualColumnsLayout`: pares de botões e campos, que se empilham quando um não cabe.
- `TrailingValueLayout`: título e valor, que desce quando não cabe ao lado.
- `LayoutFit` e `wordsWidth()`: a decisão entre coluna e linha, **por medição**, nunca por largura de tela ou escala de fonte fixas.

## Medidas

| Item | Valor (dp) |
| --- | --- |
| Margem da tela, espaço entre blocos, padding do cartão | 16, 12, 18 |
| Raio: cartão, gaveta (só em cima), widget | 24, 28, 26 |
| Raio: botão e campo, opção do seletor, ladrilho de atalho | 16, 12, 20 |
| Toque mínimo | 48 |
| Conteúdo em tela larga | no máximo 600, centralizado |
| Botão, botão compacto | 52, 48 |
| Campo, campo de busca | 54, 56; borda 1,5, ativa 2 |
| Chave | 54 × 32 |
| Linha de lista | 64 no mínimo |
| Cabeçalho, sem a barra de status | 56 |
| Ícone, ícone pequeno | 24, 20 |
| Contorno de foco | 3 |

## Componentes

Ficam em `ui/common`. Vira view própria só o que tem comportamento ou estrutura repetida; o resto é estilo. A versão de desenvolvimento traz um catálogo com todos (`app/src/debug`).

| Componente | Regra |
| --- | --- |
| Botões `Widget.TanqueCerto.Button`, `.Secondary`, `.Outline`, `.Text`, `.Delete` | Um principal por tela ou gaveta. `Delete` só na confirmação de exclusão |
| `BusyButton` | Mantém a largura, mostra "Salvando…" e ignora toques. Só depois de 200 ms |
| `FieldView` | Rótulo sempre visível acima; o exemplo não o substitui. Erro logo abaixo, dizendo o que fazer |
| `SegmentedControl` | 2 a 4 opções curtas, com ou sem ícone. Empilha quando não cabe |
| Chave (`Switch`) | Sinal de certo quando ligada. A linha inteira é tocável e vale na hora |
| `ListCardView`, `ListRowView` | Divisória só entre linhas visíveis. À direita: seta abre tela, valor abre gaveta, chave muda na hora |
| `AppSheetFragment` | Base de toda gaveta: alça, título, fechar, rolagem e teclado. Substitui os diálogos do Android |
| `DeleteSheet` | Confirma e exclui. Se falhar, continua aberta com o motivo |
| `HeaderView` | Três tipos: `brand` (Início), `tab` e `screen` (voltar, título e passo) |
| `NoticeView` | Aviso com a ação que resolve. Aviso sem ação não existe |
| `AppSnackbar` | Um por vez, 4 s, ou 8 s com ação. Nas abas, acima da barra (`above`) |
| `UndoNotice`, `CarSwitchUndo` | Desfazer que sobrevive à rotação, com o tempo que restava |
| `EmptyStateView` | Ilustração, título, uma frase, um botão e, quando houver, uma saída discreta |
| `StatView` | Número com a legenda, lido de uma vez |
| `FuelLetterView` | Letra na cor do combustível; cresce com a fonte |
| `SkeletonController`, `SkeletonView`, `SkeletonRowView`, `LoadingGate` | Ver [Espera](#espera) |
| `VehicleDrawable`, `VehicleSceneDrawable`, `VehicleSilhouetteDrawable`, `VehicleThumbnailView` | Seis carrocerias, três motos e oito cores. Uma forma por carroceria, e só a lataria muda de cor. A foto, se houver, substitui o desenho; se não abrir, volta o desenho |
| `OpenOnce` | Dois toques seguidos não abrem duas telas. Liberar em `onResume` |
| `applySystemInsets` | Único lugar que trata barras do sistema, recorte da câmera e teclado |
| `Formatters` | Único lugar que formata número, dinheiro e data |

Ícones: `ic_*`, traço de 2 dp em grade de 24, pontas redondas, sem preenchimento.

## Barra de abas

`ui/main/FloatingTabBar`: **Início, Gastos e Garagem**, cada uma com um terço da largura.

- 68 dp de altura, raio 34, margem lateral de 20, padding 6. A aba atual é um bloco cheio `brand`; o nome fica sempre visível.
- O conteúdo passa por baixo: toda aba soma à área de baixo 108 dp mais a do sistema (`applyTabInsets`). Um degradê de 116 dp separa os dois.
- Some com o teclado e não existe nas telas internas. Rolar não a esconde.
- O nome tem 13 sp, mas fica entre 13 e 15 dp, para caber. É a única exceção ao crescimento livre do texto. Faltando espaço, cede primeiro o respiro, depois a letra (`TabFit`).
- Tocar na aba atual volta ao topo. Voltar, em outra aba, leva ao Início; no Início, sai do app.
- A aba salva é lida por nome (`Tab.named`) e cai em Início se o nome não existir mais.

## Menu

O botão redondo à direita do cabeçalho das três abas abre `HeaderMenu`: um cartão de até 318 dp, raio 28, sobre o fundo escurecido. Traz a chave do widget, o tema, "Onde o widget aparece", "Exportar backup" e "Todas as configurações".

- É um `DialogFragment` da aba: sobrevive à rotação e à troca de tema, que recria a tela.
- Trocar o tema mantém o menu aberto; os outros itens o fecham antes de abrir o destino (`HeaderMenuHost`).
- O foco entra nele ao abrir e volta ao botão ao fechar.

A chave do widget, no menu e em Configurações, mostra o estado **real** do serviço (`AccessibilityAccess`): ligado, desligado, parado ou bloqueado. Bloqueado é o estado atual: a versão não declara o serviço, tocar só explica o motivo (`WidgetBlockedSheet`) e "Onde o widget aparece" some ([overlay-maintenance.md](overlay-maintenance.md#bloqueio-atual)). Nos outros, ligar abre a tela de ativação, porque só o Android liga. Desligar pede confirmação e vale na hora.

## Telas

- **Início.** Nenhum preço aparece nele: a resposta fica em Resultado. O seletor mostra o que decide a compra ("Etanol compensa até 73,1%").
- **Atalhos.** Os seis aparecem sempre que há veículo; nenhum some nem fica cinza. Se faltar algo, uma gaveta única diz o quê e resolve (`missingFor`, `ShortcutNeedSheet`). A grade tem três, duas ou uma coluna, conforme a palavra mais larga.
- **Sem veículo:** cadastro, "Só comparar preços" e, se houver o que mostrar, o histórico.
- **Digitar preços** é uma gaveta (`CompareSheet`). Quem abriu decide o que vem depois: Resultado ou o atalho que a pessoa queria.
- **Resultado:** resposta, demais combustíveis, "esse preço está bom?", origem dos preços e um só próximo passo. "Guardada no histórico" só aparece quando for verdade.
- **Histórico de preços:** preço acima da média não é erro, então nada de vermelho. O vencedor de cada linha é dito, não só colorido.
- **Gastos:** no mês em curso, só diz em quanto o anterior fechou; a diferença aparece entre meses fechados. O filtro por veículo e a divisão por combustível só aparecem quando há mais de um.
- **Garagem:** o consumo medido aparece só para o veículo em uso. A tabela da coluna "medido" está em [dominio-e-leitor.md](dominio-e-leitor.md#consumo-medido).
- **Cadastro:** três passos, com rascunho que sobrevive à rotação e ao fim do processo. Sair no meio pergunta antes de descartar.
- **Ativação e Sobre:** os textos são compromisso, exigido pelo Google Play. Se o serviço ou o que é guardado mudar, eles mudam na mesma alteração.

### Gráficos

Views próprias, sem biblioteca. As contas ficam em funções puras (`PriceChart`, `MonthChart`), em proporções; a view só desenha.

- **Preço:** linha de 2,5 dp, média tracejada, último ponto marcado, três a cinco valores redondos no eixo, que não começa em zero. Precisa de preços de dois dias. O leitor de tela recebe um resumo.
- **Meses:** barras de até 104 dp; o topo da escala é o maior mês mais 15%. Cabem até seis colunas, e o resto rola para o lado. Cada coluna é uma view, lida com o mês e o valor. Mês sem registro fica sem barra.
- **Por combustível:** barra dividida, com porcentagens que somam 100.

## UX

1. **Resposta primeiro.** Depois o número, depois a explicação.
2. **Uma ação principal por tela.** O detalhe abre em gaveta.
3. **Sem beco sem saída.** Todo vazio, erro ou aviso traz a ação que resolve.
4. **Dizer a verdade.** Estimativa se chama estimativa, preço antigo mostra a data, leitura que falhou diz que falhou. O controle mostra o estado real: se gravar falhou, volta e explica.
5. **Preservar o que a pessoa fez.** Girar a tela, trocar de tema ou de app não apaga o que foi digitado.

### Espera

- Skeleton só onde há espera de verdade: catálogo, lista de apps, histórico, Gastos, foto, print e conferência de arquivo. Início, Garagem e Configurações abrem com o conteúdo.
- Aparece depois de 200 ms e fica ao menos 400 ms, com a geometria do conteúdo real. O brilho é sincronizado e fica parado com as animações desligadas.
- Nenhuma tela cuida desses tempos sozinha: usar `SkeletonController`.
- Falha vira mensagem com "Tentar de novo". Uma recarga que falha mantém o que já estava na tela.

### Desfazer ou confirmar

O que dá para reverter usa Desfazer; o que apaga de vez pede confirmação. A exceção é excluir um abastecimento, que faz os dois: o botão fica dentro da edição, e o registro não se refaz de memória.

### Formulários

- Validar ao sair do campo ou ao enviar, nunca a cada tecla. Depois do primeiro erro, a mensagem some assim que o valor fica certo.
- O botão de enviar nunca fica apagado sem explicação. Com erro, o foco vai para o primeiro campo errado, a tela rola até ele e há uma vibração leve.
- A mensagem diz a faixa: "Informe um consumo entre 3 e 30 km/L."
- Aceitar vírgula e ponto. Vir preenchido sempre que houver dado.

### Texto

- Português do dia a dia, em `strings.xml`, com `plurals` onde houver contagem. Nada de texto solto no Kotlin ou no layout.
- Botão é verbo com objeto; nunca "OK" ou "Sim" sozinho.
- Um nome para cada coisa: **widget**, **melhor opção**, **veículo em uso**.
- Texto que muda com carro ou moto é escrito inteiro nas duas versões, por causa do gênero.

## Movimento

Explica de onde algo veio; não enfeita. Nenhum toque espera uma animação. Com as animações do Android desligadas, tudo muda direto.

| Transição | Tempo |
| --- | --- |
| Bloco da aba | Frente em 200 ms, traseira em 380 ms: ele estica na direção do destino. Cor em 180 ms, após 40 |
| Conteúdo da aba | Sai em 90 ms; entra em 210 ms, após 90, com opacidade e escala de 0,97 a 1. Não desliza para os lados |
| Menu | Abre em 240 ms a partir do botão; fecha em 140 |
| Skeleton para conteúdo, foto | 150 ms |
| Cartão do widget | Entra em 180 ms, sai em 120 |
| Botão flutuante na borda | 200 ms |

- A entrada da aba é **um** animador de 300 ms parado até 30%, e não um `startOffset`, que deixaria a aba nova piscar inteira. Ao terminar ou cancelar, opacidade e escala voltam a 1 (`TabContentMotion`).
- Números não contam de zero até o valor.

## Acessibilidade

- Toque mínimo de 48 dp. Contraste de 4,5:1 no texto e de 3:1 em ícone e borda com significado.
- Nada depende só de cor: combustível tem letra, chave tem sinal de certo, erro tem texto.
- Funciona com fonte em 200%, 320 dp de largura e paisagem. Rola; não corta.
- Grupo é lido de uma vez, título é cabeçalho, desenho ao lado do nome é decorativo.
- Gaveta, menu e cartão flutuante têm título de painel; o foco entra ao abrir e volta à origem ao fechar.
- Foco visível para teclado físico, com contorno de 3 dp.
- O recolhimento automático do widget não corre com leitor de tela.
