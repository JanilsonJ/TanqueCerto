# TanqueCerto: atualização total do app

Este diretório é o contrato para refazer o TanqueCerto inteiro: regras de cálculo, leitura de preços, dados, design system, telas, widget e documentação. Foi escrito para uma sessão nova, sem acesso à conversa que o originou.

**Situação em 23/12/2026:** as seis etapas estão implementadas, na versão 2.0. A 3.0 acrescentou Gastos, motos e motores de um tipo só, backup, print e o widget da tela inicial; as decisões e o que falta conferir estão em [plano-evolucao.md](../plano-evolucao.md#resultado-em-23122026). O planejamento partiu do commit `b060f28`.

**Próxima mudança:** a navegação, o Início, Gastos e a Garagem têm um redesenho aprovado e ainda não aplicado, em [nova-navegacao](../nova-navegacao/README.md). Nesses pontos, vale o de lá.

## O que se espera

É uma atualização completa, não um retoque. Tela, componente, classe ou regra antiga que atrapalhe o resultado deve ser substituída, sem medo de mexer no que existe e sem preguiça de terminar.

Cada item criado ou ajustado é codado do início ao fim:

1. **Nada pela metade.** Um componente só está pronto com todos os estados: normal, pressionado, foco, desabilitado, erro e carregando quando couber, nos dois temas, com TalkBack e fonte grande.
2. **Sem gambiarra.** Corrigir a causa, não o sintoma. São proibidos: `TODO`/`FIXME` entregue, `postDelayed` para esconder corrida, exceção engolida em silêncio, comparação de texto de tela para decidir regra, número mágico, cópia e cola de layout, `!!` sem prova.
3. **Sem código morto.** O que foi substituído sai no mesmo commit: layout, drawable, cor, string, estilo e classe.
4. **Sem botão de mentira.** Tudo que parece tocável funciona. Todo dado mostrado tem origem real.
5. **Escalável na medida certa.** Regra pura separada do Android, uma responsabilidade por classe, componente reutilizado. Não criar camada, interface ou biblioteca sem uso concreto.
6. **Provado.** Regra tem teste JVM. Tela tem conferência em aparelho. O que não foi conferido é dito, não presumido.
7. **Nada de perda de dados.** Quem atualizar o app mantém carros, fotos, apps escolhidos e o serviço ligado.

## Ordem de leitura

| Arquivo | Para quê |
| --- | --- |
| [etapas.md](etapas.md) | Ordem de execução, critérios de aceite, testes, riscos e definição de pronto |
| [agentes.md](agentes.md) | Divisão do trabalho entre agentes, validação no celular e encerramento |
| [arquitetura.md](arquitetura.md) | Organização do código, classes, dependências, armadilhas do Android |
| [dominio-e-dados.md](dominio-e-dados.md) | Leitor de preços, cálculo, armazenamento, migração e catálogo |
| [design-system.md](design-system.md) | Cores, tipografia, medidas, componentes, desenhos do carro e ícone |
| [ux.md](ux.md) | Carregamento, skeletons, retorno ao toque, erros, formulários, movimento e acessibilidade |
| [telas.md](telas.md) | Cada tela do app: estados, textos e ações |
| [widget.md](widget.md) | Cartão e botão flutuante |
| [referencia/](referencia/) | Uma imagem por tela (390 × 844) e `tokens.json`, com cores, ícones e desenhos |

O canvas navegável está em <https://claude.ai/artifact/SZo5cAUkt8uHq5uSeeuHbh> (acesso só do dono). Os nomes de tela usados aqui, como `Carro-Consumo`, são os mesmos do canvas e das imagens.

**Se houver divergência:** estes documentos mandam no comportamento, as imagens mandam na aparência. Contradição real entre os dois deve ser apontada ao usuário, não resolvida em silêncio.

## Os 13 pontos do pedido

| # | Pedido | Causa no código atual | Onde se resolve | Etapa |
| --- | --- | --- | --- | --- |
| 1 | Não há boa tela de início | `activity_main` mistura garagem, permissão, apps e desligar, e não mostra comparação | [Início](telas.md#início) | 3 |
| 2 | Estado vazio ruim | Sem carro, o cartão só troca o texto e mostra "Corte: —" | [Primeiro uso](telas.md#primeiro-uso), [Garagem vazia](telas.md#garagem-vazia) | 3 e 4 |
| 3 | Estado vazio ruim no widget | Não existe estado próprio, só um texto trocado | [Estados do widget](widget.md#estados) | 5 |
| 4 | Widget abre bugado sem valores | `FuelPrices.isEmpty()` conta `other`: um cupom de R$ 20,00 vira "tem preços" | [Leitor](dominio-e-dados.md#leitor-de-preços) | 1 e 5 |
| 5 | Widget bugado sem carro | O seletor só mostra um `Toast` | [Estados do widget](widget.md#estados) | 5 |
| 6 | Vantagem pouco clara | Fala em corte, razão e autonomia; se a gasolina vence, não mostra economia | [Cálculo](dominio-e-dados.md#cálculo) | 1, 3 e 5 |
| 7 | Imagem automática por link | O download já saiu, mas `applyCatalog()` → `searchImage()` abre a galeria sozinha | [Aparência do carro](telas.md#passo-3-aparência-e-nome) | 1 e 4 |
| 8 | Barra de navegação | Cada tela é uma `Activity` aberta por botão | [Barra flutuante](design-system.md#barra-flutuante) | 3 |
| 9 | Padronizar componentes | Botões de 36 a 52 dp, cantos de 8 a 18 dp, texto de 11 sp, diálogos padrão | [Componentes](design-system.md#componentes) | 2 |
| 10 | Interface limpa e atual | Só tema escuro, sem hierarquia | [Design system](design-system.md) | 2 |
| 11 | Refazer Configurações | Ícone "i" e seta do Sobre sem função, selo "Atualizada" fixo, base citada errada | [Configurações](telas.md#configurações) | 6 |
| 12 | Padronizar cabeçalhos | Cada tela monta o seu | [Cabeçalho](design-system.md#cabeçalho) | 2 |
| 13 | Corrigir o ícone | Contornos abertos e peças que se cruzam | [Ícone](design-system.md#ícone-do-app) | 2 |

## Decisões tomadas

- Navegação com quatro abas: Início, Gastos, Garagem e Configurações, em barra flutuante.
- A vantagem aparece em **R$ por km** e em **R$ por tanque**.
- O veículo é representado por um **desenho** (6 carrocerias de carro e 3 de moto × 8 cores; padrão hatch vermelho) ou por **uma foto escolhida no celular**. Nada de imagem por link.
- O widget é um cartão baixo, sempre no alto da tela, porque os apps de posto mostram os preços embaixo.
- Entre preço normal e promocional, compara-se pelo menor, com aviso e opção de trocar.
- Tanque e tipo de uso pertencem ao carro, não às configurações.
- Tema claro, escuro ou do sistema.

### Adotadas por recomendação, sem confirmação do usuário

Seguir com o padrão abaixo. São fáceis de reverter e não bloqueiam nada.

| Decisão | Padrão adotado | Alternativa |
| --- | --- | --- |
| Ícone | Gota branca com sinal de certo sobre azul-petróleo | O "T" com gota atual, corrigido (canvas, artboard `Icone`) |
| Aditivada | Vira aviso. A recomendação é sempre a de menor custo por km | Como hoje: pode recomendar a mais cara dentro da tolerância |
| Carro recém-cadastrado | Passa a ser o carro em uso, com aviso | Manter o anterior em uso |

## Restrições que não se negociam

- **Privacidade.** A árvore de acessibilidade só é percorrida depois do toque do usuário no botão ou em "Ler de novo". Nunca nos eventos.
- **Sem `INTERNET`.** O app não tem a permissão e não deve ganhar. Fonte, catálogo e desenhos vão no APK. Nenhuma telemetria.
- **Consentimento.** `OnboardingActivity` traz a divulgação exigida pelo Google Play. O texto precisa ser idêntico ao que o serviço faz.
- **Domínio puro.** Leitor, cálculo e codificação do carro não importam `android.*`.
- **Nome do serviço.** `com.tanquecerto.app.FuelCalculatorAccessibilityService` não muda de nome nem de pacote: o Android guarda a ativação por esse nome, e mudar desligaria o widget de todos.
- **Sem emulador** sem o usuário pedir. Conferência visual em aparelho real, combinada com ele.
- **Aparelho do usuário.** Não instalar, apagar dados nem abrir apps no celular dele sem autorização na própria sessão.
- **Commits.** Só quando o usuário autorizar, direto na `master` (ramos temporários de worktree são apagados após integrar), com prefixo convencional (`feat:`, `fix:`, `docs:`) e **sem `Co-Authored-By`**.
- **Idioma.** Interface, documentação e respostas em português do Brasil.

## O que ainda não foi comprovado

Tratar como hipótese até conferir:

- O leitor foi conferido no aparelho em três postos de um app da rede PostoAki. Outros apps de posto não foram lidos.
- O preço promocional pode exigir "Gerar Código Promocional" no app do posto. Não se sabe se é obrigatório.
- As telas foram vistas em um único aparelho, e não todas. Ver o resultado em [etapas.md](etapas.md#resultado-em-22122026).
- As APIs do Android citadas em [arquitetura.md](arquitetura.md) vêm de conhecimento geral, não de teste neste projeto. Confirmar na documentação ao usar.
