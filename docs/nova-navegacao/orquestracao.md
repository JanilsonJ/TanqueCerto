# Orquestração

Como dividir as [etapas](etapas.md) entre agentes. Valem também os papéis e as regras de [`docs/redesign/agentes.md`](../redesign/agentes.md): no máximo três implementadores ao mesmo tempo, contrato antes do paralelo, um dono por arquivo e worktree próprio para quem trabalha em paralelo. A divisão por etapa de lá é do projeto antigo; a que vale é a daqui.

**Reler este arquivo e a etapa atual em `etapas.md` no começo de cada etapa e sempre que o contexto for resumido.**

## O coordenador

- Distribui, integra, confere, commita, marca `etapas.md` e é o **único** que usa o celular.
- Não escreve tela nem regra. Faz só o que é pequeno: contrato entre tarefas, ajuste de integração, textos e documentos.
- Não decide produto. O que os documentos não cobrem, pergunta ao usuário.
- "O agente disse que fez" não é prova. Prova é o diff lido, a saída do comando e a tela vista.

## Tarefas

"→" depende da anterior; "+" pode ser em paralelo. O modelo é o parâmetro `model` da ferramenta de agentes.

| Etapa | Tarefa | Arquivos | Modelo |
| --- | --- | --- | --- |
| 1 | **1A** barra de três abas e troca de conteúdo | `ui/main/`, `view_tab.xml`, `activity_main.xml`, `res/animator/` | opus |
| | + **1B** `SettingsActivity`, exportação compartilhada, menu, botão nos cabeçalhos, "Adicionar carro ou moto" | `ui/settings/`, `HeaderView`, cabeçalho de `ui/home`, `ui/expenses` e `ui/garage`, manifesto | opus |
| | → aviso passageiro centralizado e textos | `AppSnackbar`, `strings_*` | coordenador |
| 2 | **2A** contrato: `PriceComparison`, `ReadingSource` no domínio, contas da tela, `HistorySnapshot` e assinaturas do repositório | `domain/history/`, interfaces de `data/history/` | opus |
| | → **2B** banco 2, migração, repositório e gravação pelas três origens | `data/history/`, `app/schemas/`, `ResultCardController`, `CompareSheet`, `CompareForm`, `ScreenshotActivity` | opus |
| | + **2C** backup | `domain/backup/`, `data/backup/`, `ui/backup/` | opus |
| | → textos de privacidade, no mesmo commit | `strings*.xml`, `README.md` | coordenador |
| 3 | **3A** Resultado, saída da gaveta e do print | `ui/result/`, `CompareSheet`, `ScreenshotActivity`, a parte de resultado de `HomeState` | opus |
| | + **3B** Histórico de preços e gráfico | `ui/history/`, `PriceHistoryDeleteSheet` | opus |
| | → **3C** Início, grade e gaveta do que falta | `ui/home/`, saída das calculadoras de `ui/expenses/` | opus |
| 4 | **4** Garagem | `ui/garage/`, classes de consumo de `ui/expenses/`, `values-night/colors_car.xml` | sonnet |
| 5 | **5** Gastos | `ui/expenses/` | opus |
| 6 | **6** Revisões por área, em paralelo e só de leitura; depois, correções e documentos | tudo | opus na revisão |

- As etapas são sequenciais. A 4 vem antes da 5 porque as duas mexem em `ui/expenses/`.
- 1A e 1B se encontram na integração: 1A tira `Tab.SETTINGS`, 1B faz a tela que o substitui. Nenhuma vai para a `master` sem a outra.
- 3C só começa com 3A integrada: as duas mexem em `HomeState`.
- O manifesto e os `strings` de uso comum ficam com o coordenador quando duas tarefas em paralelo precisarem deles. Cada tela nova tem o próprio `strings_*.xml` e `dimens_*.xml`.

## O que cada implementador recebe

O agente começa sem saber nada. Copiar e preencher:

```text
Projeto: D:\Projetos\TanqueCerto (Android, Kotlin, XML). Seu worktree: <caminho>.
Antes de tudo: git log -1 deve mostrar <commit>. Copie local.properties da raiz do projeto.

Objetivo: <uma frase>. Etapa <n>, tarefa <id> de docs/nova-navegacao/etapas.md.

Leia inteiros: CLAUDE.md, AGENTS.md, docs/nova-navegacao/<telas.md ou dados.md>, seções <...>,
e a tabela "Armadilhas" de etapas.md. Abra as imagens <...> de docs/nova-navegacao/referencia/.
Leia o código atual antes de mudar: <arquivos>.

Pode criar ou alterar só: <arquivos>. Precisa de outro? Pare e me avise.
Contrato a respeitar: <tipos e assinaturas>.

Regras: corrigir a causa, nunca contornar. Proibido: TODO, postDelayed para esconder corrida,
exceção engolida, regra decidida por texto de tela, número mágico, layout copiado, "!!" sem prova,
teste ajustado para passar, aviso do lint silenciado sem motivo escrito. O que for substituído sai
junto: layout, string, cor, classe e teste. Regra fica em função pura, com teste que falharia se ela
quebrasse. Siga o estilo dos arquivos vizinhos.
Todos os estados: normal, vazio, carregando, erro, dois temas, fonte em 200%, TalkBack, rotação.
Não use o celular, não faça commit na master, não crie agentes.

Pronto quando: <critérios da etapa>, e passa:
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug

Devolva: arquivos alterados, saída real dos comandos, decisões tomadas, o que ficou sem verificar e
qualquer ponto em que o documento não bate com o código. Se travar duas vezes no mesmo erro, pare e
explique a causa provável, sem contornar.
```

## Fechamento de cada etapa

1. Ler o relato e o **diff inteiro** de cada tarefa. Procurar o que é proibido acima, arquivo fora da lista e teste apagado ou enfraquecido.
2. Integrar na `master` e resolver conflito entendendo os dois lados.
3. Rodar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` e comparar com a base anotada no início.
4. Chamar um **revisor novo**, que não escreveu o código, só de leitura, com o diff, os documentos e as imagens. Pedir: item não cumprido, estado faltando, gambiarra, código morto, teste que não prova nada, risco de perda de dados. Cada achado com arquivo, linha e consequência.
5. Conferir cada achado no código. Os reais voltam para o implementador; os falsos são descartados com o motivo.
6. Instalar por cima no aparelho e percorrer o "Pronto quando" da etapa, comparando a tela com as imagens.
7. Rodar a verificação de novo se algo mudou, marcar `etapas.md` e commitar.
8. Apagar worktrees e ramos temporários já integrados, conferindo antes que não há nada fora do commit.
9. Relatar ao usuário em poucas linhas: feito, testado, **não testado** e o que precisa dele.

## Quando parar e perguntar

- Documento e código se contradizem, ou o documento não cobre o caso, e a escolha muda o que a pessoa vê.
- A instalação pede para desinstalar, ou o aparelho conectado não é o de teste.
- Um teste da base passa a falhar por motivo não entendido.
- Dois agentes falharam na mesma tarefa. Não tentar um terceiro com o mesmo pedido: rever a causa.
