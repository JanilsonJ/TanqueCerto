# Nova navegação, Início, Gastos e Garagem

Contrato para aplicar no app o redesenho aprovado pelo usuário em 23/12/2026. Foi escrito para uma sessão nova, sem acesso à conversa que o originou. **Nada daqui está implementado ainda**: o andamento fica em [etapas.md](etapas.md).

Parte da versão 3.0, commit `9322d1b`. Se o código mudou depois disso, vale o código.

## O pedido

| # | Pedido do usuário | O que foi decidido |
| --- | --- | --- |
| 1 | Tirar Configurações da barra; botão no topo com atalhos e acesso às configurações completas | Botão no cabeçalho das três abas, que abre um menu. Configurações vira tela própria |
| 2 | Início sem os últimos preços vistos, talvez com uma tela de histórico | O resultado vai para a tela **Resultado**; os preços, para **Histórico de preços** |
| 3 | Início só com atalhos, como app de banco | Atalhos em grade, com "Etanol ou gasolina?" maior que os outros, porque é a razão do app |
| 4 | Abas centralizadas e transição melhor | Três abas de largura igual, bloco que estica até a aba nova e conteúdo que esmaece |
| 5 | Gastos com cara de app financeiro | Só dinheiro: total, seis meses em barras, divisão por combustível e lista |
| 6 | Melhorias na Garagem, de que o usuário já gosta | Consumo medido ao lado do cadastrado, cena noturna e botão de adicionar embaixo. A estrutura fica |

O usuário escolheu a proposta principal. As versões B do canvas (Início com todos os atalhos iguais e Gastos sem gráfico) foram **descartadas**: não implementar.

## Ordem de leitura

| Arquivo | Para quê |
| --- | --- |
| [telas.md](telas.md) | Cada tela: conteúdo, estados, textos, medidas e movimento |
| [dados.md](dados.md) | Histórico de comparações: banco, gravação, backup e privacidade |
| [etapas.md](etapas.md) | Ordem de execução, arquivos, testes, armadilhas e critérios de aceite |
| [orquestracao.md](orquestracao.md) | Divisão entre agentes, modelo do pedido e fechamento de cada etapa |
| [referencia/](referencia/) | Uma imagem por tela (390 dp de largura, escala 1,5) e `tokens.json`, com cores e ícones novos |

O canvas navegável está em <https://claude.ai/artifact/Vax1DLNsnDRckkh8Pg1Qap> (acesso só do dono). O protótipo dele simplifica duas coisas: a chave do widget liga na hora, e atalhos sem tela nova só mostram um aviso.

**Se houver divergência:** estes documentos mandam no comportamento e nos textos; as imagens, na aparência. Carros, preços e nomes de app das imagens são exemplos.

## O que continua valendo

- As regras de "O que se espera" e "Restrições que não se negociam" de [`docs/redesign/README.md`](../redesign/README.md): nada pela metade, sem código morto, sem botão de mentira, sem perda de dados, sem internet, leitura da tela só depois do toque.
- O design system de [`docs/redesign/design-system.md`](../redesign/design-system.md) e as regras de [`ux.md`](../redesign/ux.md), salvo o que [telas.md](telas.md#o-que-muda-nas-regras-atuais) altera.
- As telas não citadas aqui ficam como estão: cadastro do veículo, registro de abastecimento, viagem, print, apps monitorados, ativação, restauração, Sobre, cartão flutuante e widget da tela inicial.

Onde estes documentos discordarem de `docs/redesign/`, valem estes. A última etapa leva o que ainda vale para os documentos definitivos e apaga os dois diretórios.

## Limites conhecidos

- **Pesquisa:** o padrão de Configurações fora da barra vem do [guia do Android](https://developer.android.com/design/ui/mobile/guides/patterns/settings); o Início como central de atalhos, da [NN/g](https://www.nngroup.com/articles/mobile-navigation-patterns/); a troca de aba sem deslize lateral, do [Material](https://m1.material.io/components/bottom-navigation.html) (versão 1, não mais mantida). Os apps financeiros foram vistos só por páginas de ajuda do Copilot e pela loja do Fuelio. Não houve teste com usuários.
- **Mockups:** foram conferidos em renderização no computador, nunca no aparelho. Medida que não ficar boa no celular pode ser ajustada, com aviso ao usuário.
- **Não desenhados:** empate, estimativa, preço faltando, consumo faltando, motor de um tipo só, lembrete da gasolina, widget parado, telas vazias, fonte grande e paisagem. O comportamento está em [telas.md](telas.md); o visual segue os componentes que já existem.
