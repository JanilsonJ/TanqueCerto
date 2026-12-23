# Design system

Um componente para cada função, usado em todas as telas e no widget. Nenhuma tela define cor, raio, tamanho de texto ou altura por conta própria.

Valores completos, inclusive os traços dos ícones e dos carros, em [`referencia/tokens.json`](referencia/tokens.json). Imagens: `Cores-e-Tipo`, `Componentes`, `Barra-de-Navegacao`, `Carros` e `Icone`, em [`referencia/`](referencia/). 1 px do design = 1 dp.

## Cores

Os nomes à esquerda são os recursos a criar em `values/colors.xml` e `values-night/colors.xml`. Os layouts usam atributos do tema (`?attr/...`), nunca a cor direta nem hexadecimal.

| Recurso | Uso | Claro | Escuro | `tokens.json` |
| --- | --- | --- | --- | --- |
| `background` | Fundo das telas | `#F2F5F4` | `#0C1416` | `bg` |
| `surface` | Cartões, listas, gavetas, barra | `#FFFFFF` | `#162124` | `sf` |
| `surfaceAlt` | Seletor, blocos, skeleton | `#E6EDEC` | `#223034` | `sf2` |
| `textPrimary` | Texto | `#10201F` | `#EAF1F1` | `ink` |
| `textSecondary` | Texto de apoio | `#526367` | `#A3B4B7` | `mut` |
| `outline` | Divisórias e bordas | `#D5DEDD` | `#2D3C40` | `line` |
| `outlineStrong` | Borda do campo | `#75868A` | `#6B7F84` | `lineStrong` |
| `brand` | Marca e ação principal | `#0B5563` | `#86D3E0` | `pri` |
| `onBrand` | Texto sobre a marca | `#FFFFFF` | `#00343D` | `on` |
| `brandSoft` | Ação secundária e seleção | `#D2E8EB` | `#154550` | `pc` |
| `onBrandSoft` | Texto sobre a marca suave | `#083F4A` | `#CBECF1` | `onpc` |
| `winner` | Bloco da melhor opção | `#0B5563` | `#86D3E0` | `win` |
| `onWinner` | Texto no vencedor | `#FFFFFF` | `#00282F` | `winInk` |
| `onWinnerSoft` | Texto de apoio no vencedor | `#CFE5E8` | `#0A3F49` | `winMut` |
| `attention` | Ponto do botão flutuante | `#FFC845` | `#FFC845` | `sun` |
| `warning` / `onWarning` | Avisos | `#FFEFD2` / `#6E3E00` | `#41300F` / `#FFDFA3` | `warn` / `warnInk` |
| `error` / `errorSoft` | Erro e exclusão | `#B3261E` / `#FBE3E1` | `#FFB4AB` / `#4A1C19` | `err` / `errc` |
| `onError` | Texto no botão de exclusão | `#FFFFFF` | `#5B0F0A` | (só aqui) |
| `success` / `successSoft` | Widget ligado | `#17693B` / `#D9F0E1` | `#93DBAF` / `#163D27` | `ok` / `okc` |
| `scrim` | Atrás das gavetas | `#061012` a 52% | igual | (só aqui) |

Contraste calculado: os pares de texto conferidos ficam entre 5,0:1 e 16,3:1 nos dois temas (o mínimo do WCAG AA é 4,5:1). Par novo exige conta nova.

**Diferença em relação às imagens:** nelas, a borda do campo usa `outline`, com contraste de só 1,4:1. O mínimo para a borda que delimita um campo é 3:1, por isso o app usa `outlineStrong` (3,5:1 ou mais). `outline` fica só para divisórias e enfeites.

**Combustível.** Cor fixa nos dois temas, texto branco, e **sempre** com a letra: cor sozinha não identifica nada.

| Combustível | Letra | Cor | Nome completo | Nome curto (widget) |
| --- | --- | --- | --- | --- |
| Etanol | E | `#1B7F47` | Etanol | Etanol |
| Gasolina comum | C | `#B94F07` | Gasolina comum | Comum |
| Gasolina aditivada | A | `#2A4FB5` | Gasolina aditivada | Aditivada |
| Diesel | D | `#5B6470` | Diesel | Diesel |
| Diesel S10 | S10 | `#8A3FA8` | Diesel S10 | Diesel S10 |

**Regra de uso.** A cor de marca aponta a melhor opção e a ação principal. Verde, laranja e azul só identificam combustível. Vermelho só para erro e exclusão. Amarelo e laranja-claro só para aviso.

## Tipografia

**Figtree**, licença OFL, embutida em `res/font/` com o arquivo da licença no projeto. Sem download em tempo de execução, já que não há internet.

| Estilo | Tamanho | Peso | Onde |
| --- | --- | --- | --- |
| `Display` | 34 sp | 800 | R$ por km no Início |
| `Title` | 28 sp | 800 | Título das abas |
| `CardTitle` | 25 sp | 800 | Nome do combustível vencedor |
| `WidgetTitle` | 22 sp | 800 | Veredito no widget |
| `Heading` | 21 sp | 800 | Gaveta, carro em destaque, estado vazio |
| `ScreenTitle` | 20 sp | 800 | Título de tela interna |
| `Price` | 20 sp | 800 | R$ por km no widget |
| `Input` | 17 sp | 700 | Valor nos campos |
| `Body` | 16 sp | 700 em item, 500 em texto | Itens e botões |
| `Support` | 15 sp | 500 | Explicações |
| `Caption` | 14 sp | 500 | Apoio, rótulo de campo (700) |
| `Small` | 13 sp | 500 | Mínimo absoluto |

- Tamanho sempre em `sp`. Nada abaixo de 13 sp.
- Valores em dinheiro usam algarismos de largura igual (`fontFeatureSettings="tnum"`). Conferir se o arquivo da Figtree traz o recurso; sem ele, alinhar à direita basta.
- Entrelinha: 1,2 em títulos, 1,35 a 1,45 em texto.
- Frases com só a primeira letra maiúscula. Nada de texto todo em maiúsculas.

## Medidas

| Item | Valor |
| --- | --- |
| Margem lateral da tela | 16 dp |
| Espaço entre blocos | 12 dp |
| Padding do cartão | 18 dp |
| Raio: cartão e lista | 24 dp |
| Raio: gaveta | 28 dp, só em cima |
| Raio: widget | 26 dp |
| Raio: botão e campo | 16 dp |
| Raio: etiqueta | metade da altura |
| Alvo mínimo de toque | 48 × 48 dp |
| Conteúdo em tela larga | no máximo 600 dp, centralizado |

Os botões de ícone medem 44 px nas imagens. No app, a área de toque é 48 dp, sem mudar o desenho.

## Componentes

Estilos em `res/values/styles_*.xml`. Vira `View` própria só o que tem comportamento ou se repete com estrutura: cabeçalho, linha de lista, campo, letra do combustível, desenho do carro, barra, aviso, estado vazio e skeleton.

### Botão

| Tipo | Aparência | Quando |
| --- | --- | --- |
| Principal | `brand`, texto `onBrand` | No máximo um por tela ou gaveta |
| Secundário | `brandSoft`, texto `onBrandSoft` | Alternativa relevante |
| Contorno | borda 1,5 dp `outline`, texto `brand` | Alternativa neutra, como "Manter" |
| Discreto | só texto `brand` | Sair ou adiar |
| Exclusão | `error`, texto `onError` | Só na confirmação de exclusão |

52 dp de altura; 48 dp em cartões e no widget. Raio 16, texto 16 sp peso 700, ícone opcional de 20 dp à esquerda. Pressionado: ripple da cor do texto. Foco: contorno de 3 dp. Desabilitado: 38% de opacidade. Trabalhando: ver [ux.md](ux.md#botões-que-esperam). O texto quebra em duas linhas antes de cortar.

### Campo

Rótulo sempre visível acima (14 sp, peso 700); o texto de exemplo nunca substitui o rótulo. Caixa de 54 dp, raio 16, borda 1,5 dp `outlineStrong`. Em edição, 2 dp `brand`. Com erro, 2 dp `error`, com a mensagem de 13 sp logo abaixo dizendo o que fazer. Prefixo ("R$"), sufixo ("km/L", "litros", "/L") e letra do combustível são opcionais. O campo de busca do carro tem 56 dp e botão de limpar.

### Seletor

Trilho `surfaceAlt`, raio 16, padding 4. Opções com 48 dp e raio 12. A selecionada fica em `surface`, peso 800. Para 2 ou 3 opções curtas. O leitor de tela anuncia seleção e posição.

### Chave

54 × 32 dp, com sinal de certo quando ligada, para o estado não depender só da cor. A linha inteira é tocável e a mudança vale na hora, sem botão Salvar. **Exceção:** a chave do widget, ver [telas.md](telas.md#chave-do-widget).

### Lista

Cartão raio 24 com linhas de 64 dp, divisória de 1 dp entre elas, nunca depois da última. Título 16 sp peso 700, apoio 14 sp. À direita: seta (abre tela), valor (abre gaveta) ou chave (muda na hora). Uma linha sem ação não leva seta.

### Gaveta

Substitui **todos** os diálogos do Android. `BottomSheetDialog` com tema próprio: raio 28 em cima, alça de 36 × 4 dp, título 21 sp, botão fechar, padding 20. Fecha por arraste, toque fora, voltar e X. Sobe com o teclado e rola se não couber. Passa por cima da barra de navegação.

### Cabeçalho

- **De aba:** título 28 sp à esquerda e, se houver, uma ação à direita.
- **Interno:** botão voltar, título 20 sp e, no cadastro, "1 de 3" à direita.

84 dp nas imagens, já com a barra de status simulada. No app: área da barra de status (via insets) mais 56 dp de conteúdo. O título é marcado como cabeçalho para o leitor de tela.

### Etiqueta, aviso e progresso

- **Etiqueta:** 13 sp peso 700, padding 11 × 5. Usos: "Em uso no widget", "Sempre ativo".
- **Aviso:** cartão `warning` com ícone, título, uma frase e a ação que resolve. Aviso sem ação não existe.
- **Progresso do cadastro:** três barras de 4 dp com 6 dp entre elas, lidas como "Passo 1 de 3".

### Aviso passageiro (snackbar)

Confirma uma ação e permite desfazer. Fundo `textPrimary`, texto `background`, ação `#86D3E0` no claro e `#0B5563` no escuro. Mínimo de 52 dp, raio 16, 12 dp acima da barra flutuante. Imagem: `Garagem-Aviso`. Quando usar: [ux.md](ux.md#retorno-a-cada-ação). No app, substitui todos os `Toast`.

### Skeleton

Ossos em `surfaceAlt`: linha de texto com 16 dp de altura e raio 8, apoio com 12 dp e raio 6, ícone de 40 dp com raio 12, chave de 54 × 32 dp. Ocupam **a mesma caixa** da linha real. Imagens: `Apps-Carregando`, `Carro-Buscar-Carregando`. Regras em [ux.md](ux.md#carregamento-e-skeletons).

### Seletor de carro

48 dp ou mais, fundo `surfaceAlt`, raio 16: miniatura de 42 dp, nome, apoio ("Uso na cidade") e seta para baixo. Abre a gaveta de troca. Com um só carro, abre a mesma gaveta, com o atalho de cadastrar outro.

## Barra flutuante

Imagem: `Barra-de-Navegacao`.

| Regra | Valor |
| --- | --- |
| Tamanho | 68 dp de altura, raio 34, 20 dp de margem lateral, padding 6 |
| Posição | 20 dp acima da área de gestos ou dos três botões, lida dos insets |
| Aba | 56 dp de altura, raio 28, largura conforme o nome, ícone 24 dp e nome 13 sp **sempre visível** |
| Aba atual | Bloco cheio `brand`, texto `onBrand`, peso 800 |
| Outras | Texto `textSecondary`, peso 600 |
| Separação | Sombra e borda de 1 dp `outline` (no escuro, a borda é o que separa) |
| Fundo | Degradê de 116 dp de `background` até transparente, sem receber toque |
| Conteúdo | Passa por baixo. Toda lista tem espaço extra embaixo: altura da barra + 20 dp + área do sistema + 20 dp |
| Onde aparece | Só nas quatro abas. Some com teclado, no cadastro e nas telas internas |
| Rolagem | Não se esconde |
| Fonte grande | O nome para de crescer em 15 sp, para caber em 360 dp. É a única exceção ao crescimento livre do texto |
| Tocar na aba atual | Volta a lista ao topo |
| Leitor de tela | Diz nome, papel de aba, posição e se está selecionada |

O `BottomNavigationView` do Material não entrega largura conforme o nome nem bloco cheio sem forçar o componente. Usar uma `View` própria, `FloatingTabBar`, com quatro itens fixos. Se os nomes não couberem, primeiro diminui o respiro e depois a letra, igual em todos (`TabFit`).

## Desenhos do carro

Imagem: `Carros`. Traços em `tokens.json`, chave `desenhosDoCarro`.

- Seis carrocerias: Hatch, Sedã, SUV, Picape, Perua e Minivan. Oito cores: Branco, Prata, Cinza, Preto, Vermelho, Azul, Verde e Marrom. Padrão: **hatch vermelho**.
- É **uma forma por carroceria, não um arquivo por cor**. Só a lataria muda de cor.
- Camadas, de trás para frente: contorno claro (só no escuro), lataria, faixa inferior preta a 20%, vidros, porta e maçanetas, farol, lanterna, rodas.
- No carro preto, os vidros usam `#8FA9B1`, senão somem.
- Implementação: um `Drawable` próprio, `VehicleDrawable(body, color)`, que lê os traços com `PathParser` do androidx e pinta por camada. Evita manipular `VectorDrawable` com reflexão. Os traços dos carros ficam em `VehicleShapes.kt`; os das motos, em `MotorcycleShapes.kt`.
- Três motos: Street, Scooter e Trail, no mesmo sistema de camadas. O contorno claro da moto envolve o conjunto todo, porque ela não tem uma lataria única.
- Dois usos: **miniatura** (proporção 2:1) e **cena**, com rua, prédio e árvore, no cartão grande da Garagem e na prévia do cadastro. O fundo da cena é um `VectorDrawable` comum.
- Leitor de tela: "Desenho de hatch vermelho". Em miniatura ao lado do nome do carro, é decorativo e deve ser ignorado.

## Ícones

Traço de 2 dp em grade de 24, pontas redondas, sem preenchimento, um estilo só. Traços em `tokens.json`, chave `icones`; converter para `VectorDrawable` com o prefixo `ic_`, substituindo os atuais. Todo ícone tocável tem descrição. O decorativo é ignorado pelo leitor.

## Ícone do app

Imagem: `Icone`. Gota branca com o sinal de certo em `#0B5563`, sobre fundo `#0B5563`.

- Adaptativo de 108 dp, desenho dentro dos 66 dp que nenhum aparelho corta.
- Traços em `tokens.json`, chave `marca`.
- Camada monocromática para ícones com tema (Android 13+): nela, o certo precisa ser **vazado** na gota, senão some.
- O mesmo desenho aparece no Início, no botão flutuante, na tela Sobre e na abertura do app.
- Conferir em 48 e 24 dp, em círculo, quadrado arredondado e quadrado.
