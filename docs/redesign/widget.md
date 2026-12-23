# Widget

O botão flutuante e o cartão de resultado desenhados pelo serviço de acessibilidade sobre o app do posto. O canvas tem uma versão para testar: `Widget-Interativo`.

O cartão atual tem cerca de 425 dp de altura e abre embaixo, em cima dos preços. O novo tem cerca de 213 dp e **fica sempre no alto**, também ao corrigir preços.

## Cartão de resultado

Imagens: `Widget-Etanol`, `Widget-Gasolina`, `Widget-Escuro`.

1. **Veredito** (22 sp): "Etanol compensa", "Gasolina compensa" ou "Aditivada compensa". Abaixo, "**R$ 10,49** a menos por tanque". À direita, ler de novo e fechar.
2. **Carro**: miniatura e "Custo por km no **Onix 1.0** ▾". Tocar troca de carro. À direita, o lápis de corrigir preços.
3. **Combustíveis** lado a lado, do menor para o maior custo por km: letra, nome curto, "R$ 0,44" (20 sp) e "litro a 4,09". O vencedor é preenchido em `winner`. Tocar em um bloco abre a correção já naquele preço.

4. **Média e "Abasteci"**, na última linha: se o preço do recomendado está abaixo, na média ou acima da média das leituras daquele app, só quando há leituras que bastem; e o botão que abre o registro já preenchido.

Nada além disso no caso comum. Corte, percentual e consumo ficam no app.

| Medida | Valor |
| --- | --- |
| Margem lateral | 10 dp; largura máxima 480 dp, centralizado |
| Topo | Barra de status e recorte da câmera (insets) + 8 dp |
| Raio, padding | 26 dp, 10 dp |
| Espaço entre blocos | 6 dp |
| Altura máxima | 60% da tela; passou disso, rola por dentro |

Com fonte grande ou tela estreita, se três blocos não couberem, viram linhas empilhadas. Nunca cortar um valor. A escolha é por medição, não por modelo de aparelho.

## Estados

A ordem é a da verificação. **O primeiro que se aplica vence.**

| # | Situação | Imagem | Título e apoio | Ações |
| --- | --- | --- | --- | --- |
| 1 | Leitura falhou ou não há preço de combustível | `Widget-Sem-Precos` | "Não há preços aqui". "Abra a página do posto que mostra os preços." Se a leitura falhou: "Não consegui ler esta tela" | Ler de novo, Digitar |
| 2 | O mesmo combustível aparece mais de uma vez, com preços diferentes | `Widget-Varios-Postos` | "Qual preço você vai pagar?" | Escolher um preço por combustível, Comparar |
| 3 | Falta o preço de um tipo que o motor usa. Sem nenhum preço útil, o apoio é "Os preços encontrados são de outros combustíveis." e dá para trocar de carro | `Widget-Preco-Faltando` | "Falta o preço da gasolina". "Etanol lido: R$ 4,09 o litro" | Campo que falta e Comparar |
| 4 | Nenhum carro cadastrado | `Widget-Sem-Carro` | "Etanol tende a compensar" ou "Gasolina tende a compensar". "Estimativa: está a 66% do preço da gasolina" | Cadastrar carro e ver por km |
| – | Motor de um tipo só, a gasolina ou a diesel | – | "Gasolina comum: R$ 0,45 por km" | Nenhum bloco preenchido; nunca aponta vencedor |
| 5 | Diferença menor que 1% | `Widget-Empate` | "Dá quase na mesma". "Muda só R$ 1,25 por tanque" | Nenhum bloco preenchido |
| 6 | Há um vencedor | `Widget-Etanol` | Ver acima | |

**Preço promocional** não é um estado: é um complemento de 5 e 6 (`Widget-Promocao`), e também da estimativa sem carro. Quando um combustível traz dois preços juntos, usa-se o menor e uma linha embaixo diz "Com o preço promocional do app", com o botão "Usar o normal". Usando o normal: "Com o preço normal" e "Usar o promocional".

Outros complementos, um por vez, nesta prioridade: promocional, falta da comum, aviso da aditivada.

- **Sem gasolina comum:** "Comparado com a aditivada. Este posto não mostrou a comum."
- **Aditivada por pouco a mais:** só quando a comum venceu e a diferença está na tolerância. "A aditivada sai só R$ 0,10 a mais por litro."

Detalhes que evitam erro:

- **Preços repetidos:** as opções aparecem na ordem da tela, com a primeira de cada já marcada. Mais de dois valores rolam na horizontal. O app não sabe de que posto é cada preço, por isso pergunta em vez de deduzir. Preços iguais contam como um só.
- **Combustível sem o tipo do carro:** veículo sem o consumo de um tipo que o motor usa não chega ao resultado. Mostra "Falta o consumo do etanol" e abre a edição.
- **Sem carro:** o botão abre o cadastro no app. Os preços já foram salvos como última leitura; ao terminar, o Início mostra o resultado com eles.

## Corrigir preços

Imagem: `Widget-Corrigir`. "Corrigir preços", "Valor do litro, em reais", um campo por combustível do motor e "Comparar", tudo acima do teclado.

- Abre com o foco no campo tocado e o texto selecionado.
- Campo vazio significa que o posto não tem aquele combustível.
- Erro no próprio campo. Faixa em [ux.md](ux.md#formulários).
- O X volta ao resultado anterior sem perder nada. Ler de novo descarta a correção.
- Preço corrigido passa a ser a última leitura.

## Trocar de carro

Imagem: `Widget-Trocar-Carro`. "Qual carro?" com a lista no próprio cartão. Tocar troca, recalcula e volta ao resultado. A troca vale também no app. Com um só carro, a lista mostra esse carro e "Cadastrar outro carro".

## Botão flutuante

Imagem: `Botao-Flutuante`.

- 56 dp, com a marca. Substitui o de 52 dp.
- **Lembra a posição:** ao soltar, encosta na lateral mais próxima. Guarda o lado e a altura em proporção da área útil, para valer após girar a tela. O valor antigo de lado inicial é aproveitado na primeira vez.
- **Ponto amarelo** só quando não há carro cadastrado.
- **Ocultar:** ao arrastar, surge embaixo um alvo com X. Soltar nele esconde o botão **até sair do app do posto**. Substitui o toque longo de hoje, que some por 2 segundos e ninguém descobre.
- Some enquanto o cartão está aberto e volta ao fechar.
- Leitor de tela: "Comparar preços com o TanqueCerto", com a ação extra "Ocultar até sair deste app", já que arrastar não funciona com TalkBack.
- Não há estado "lendo": a leitura é feita de uma vez.

## Fechar

- Pelo X, ao sair do app do posto ou por tempo.
- **15 segundos sem toque de verdade.** Todo toque no cartão reinicia a contagem. Hoje ela corre mesmo com a pessoa mexendo.
- Não corre ao digitar, com o dedo na tela, com TalkBack ligado nem se a opção estiver desligada.

## Comportamento do serviço

**Foco.** O cartão atual é focável o tempo todo e rouba o teclado e o botão voltar do app do posto. O novo usa `FLAG_NOT_FOCUSABLE` e só fica focável nos estados com campo. Aí, voltar fecha a edição, não o app do posto.

**Saída do app.** Hoje, qualquer mudança de janela de outro pacote esconde tudo, inclusive a cortina de notificações. Decidir pela janela de aplicativo que está de fato na frente, em `windows`, e não só pelo pacote do evento. Isso consulta o pacote da janela, **não o conteúdo**; a garantia de privacidade continua.

**Ocultar.** `temporarilyHidden` volta a `false` a cada mudança de tela dentro do próprio app do posto, o que traria o botão de volta. Só deve voltar após a saída do app.

**Custo por evento.** O serviço lê preferências e a lista de teclados a cada evento. Guardar os dois em memória e atualizar por ouvinte ou ao reconectar.

**Tema.** O serviço não é uma `Activity` e não herda o tema escolhido. Criar o contexto com a configuração de claro ou escuro do ajuste antes de inflar, e refazer ao mudar.

**Rotação e tela dividida.** `onConfigurationChanged` recalcula posição e largura do que estiver aberto, preservando o estado.

**Leitura.** Continua restrita à janela do app monitorado (`targetAppRoot`), feita só após o toque. Textos vistos no app real: rótulo, preço normal e preço promocional em sequência, com ponto decimal e sem "R$". Desde a 3.0 o leitor usa a ordem **e** a posição, e só a ordem quando as posições não servem, porque após rolar elas já vieram desatualizadas. Regras em [dominio-e-dados.md](dominio-e-dados.md#leitura-pela-posição).

**Nós fora da área visível.** A lista de postos continuava na árvore ao abrir um posto. Testar `isVisibleToUser` no aparelho antes de adotar: os preços costumam ficar abaixo da dobra, e o filtro pode escondê-los. Se atrapalhar, não filtrar e ajustar o texto da ativação.

**Registro.** `FUEL_PARSER` só com o registro detalhado ligado, e só com preços. Nunca com os textos da tela.

## O que muda no código

`FuelCalculatorAccessibilityService` tem 519 linhas e faz tudo. Passa a cuidar só de eventos e ciclo de vida. O resto vai para as classes descritas em [arquitetura.md](arquitetura.md#widget). Saem `layout_fuel_result.xml`, `layout_floating_widget.xml` e a barra de comparação com corte.
