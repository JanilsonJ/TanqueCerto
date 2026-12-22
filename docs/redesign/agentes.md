# Execução com vários agentes

Como dividir as [etapas](etapas.md) entre agentes sem conflito. Reler este arquivo e os itens marcados em `etapas.md` sempre que o contexto for resumido ou a sessão recomeçar.

## Papéis

| Papel | Faz | Não faz |
| --- | --- | --- |
| **Coordenador** (sessão principal) | Define contratos, distribui, integra, roda a verificação completa, commita, marca `etapas.md`, usa o celular | Aceitar um relato sem conferir o código |
| **Implementador** | Uma tarefa, só nos arquivos dela, com testes | Commit na `master`, arquivos de outro, celular |
| **Revisor** (agente novo, que não escreveu o código) | Compara a etapa com os documentos e as imagens | Corrigir. Só aponta, com arquivo, linha e consequência |

## Regras

1. **No máximo três implementadores ao mesmo tempo.** Cada build do Gradle usa cerca de 2 GB de memória.
2. **Contrato antes do paralelo.** O coordenador cria e commita os tipos e assinaturas que duas tarefas compartilham. Só então distribui.
3. **Um dono por arquivo.** Se a tarefa precisar mexer no arquivo de outro, para e avisa o coordenador.
4. **Cada implementador em paralelo usa um worktree próprio**, partindo da `master` atual. Conferir com `git log -1` no worktree antes de começar. `local.properties` não vai para o Git: copiar da raiz do projeto, senão o build não acha o SDK.
5. **Ramos de worktree são temporários.** O coordenador integra na `master`, apaga ramo e worktree já integrados, e não deixa sobras. Antes de apagar, confirmar que não há nada fora do commit.
6. **Só o coordenador mexe em** `AndroidManifest.xml`, `build.gradle.kts`, `themes.xml`, `colors.xml`, `CLAUDE.md` e nos documentos. Textos e medidas ficam em arquivos por área (`strings_garage.xml`, `dimens_widget.xml`) para não haver disputa.
7. **Tarefa pequena ou sequencial não vira agente.** O coordenador faz.
8. **Travou duas vezes no mesmo erro:** parar, ler a documentação oficial e repensar a causa. Não contornar.

## O que cada implementador recebe

Um agente começa sem saber nada. A tarefa precisa trazer:

- Objetivo em uma frase e a etapa correspondente.
- Documentos e seções a ler **inteiros**, e as imagens de `referencia/` a abrir.
- Arquivos que pode criar ou alterar, e o contrato que deve respeitar.
- As regras de "O que se espera" e "Restrições", do [README](README.md).
- Critério de pronto e testes exigidos.
- O que devolver: arquivos alterados, testes com a saída real, decisões tomadas e **o que ficou sem verificar**.

## Divisão

"→" quer dizer que depende do anterior. "+" quer dizer em paralelo.

| Etapa | Ordem |
| --- | --- |
| 1 | Contratos de `domain/` (coordenador) → **1A** leitor, comparador e entrada numérica + **1B** `VehicleCodec`, lojas e migração + **1C** catálogo, leitura e busca → integração no serviço e nas telas atuais |
| 2 | Cores, temas, fonte e estilos (coordenador) → **2A** componentes, skeleton e avisos + **2B** `CarDrawable`, ícones e ícone do app → tela de componentes em `src/debug` |
| 3 | `MainActivity` e `FloatingTabBar` (coordenador) → **3A** Início e gavetas |
| 4 e 5 | **4A** Garagem e gavetas + **4B** cadastro, busca e fotos + **5A** `WidgetState`, `FuelWidgetView` e testes → **5B** controladores, leitura da árvore e serviço |
| 6 | **6A** Configurações e Apps + **6B** Ativação e Sobre → limpeza e documentação (coordenador) |

As etapas 4 e 5 podem andar juntas porque não compartilham arquivos. Cada uma tem seu commit.

## Fechamento de cada etapa

1. Integrar e ler o diff inteiro.
2. Rodar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` na `master`.
3. Chamar o revisor, com os documentos da etapa e o diff. Pedir: item não cumprido, estado faltando, gambiarra, código morto, teste que não prova nada e risco de perda de dados.
4. Conferir cada apontamento no código. Corrigir os reais.
5. Rodar a verificação de novo, marcar `etapas.md` e commitar.

Item só é marcado com prova. "O agente disse que fez" não é prova.

## Validação final no celular

Só o coordenador usa o celular, com a autorização do usuário na sessão. Não usar emulador.

1. **Guardar os dados antes de tudo**, fora do repositório. O app instalado é de depuração, então `adb exec-out run-as com.tanquecerto.app` consegue ler `shared_prefs/` e `files/vehicle_images/`. Se não conseguir copiar, parar e avisar.
2. Instalar por cima com `adb install -r`. Se a assinatura for recusada, **não desinstalar**: avisar.
3. Conferir se carros, fotos, apps escolhidos e carro em uso continuam certos.
4. Percorrer a tabela de [conferência no aparelho](etapas.md#conferência-no-aparelho) e os critérios de cada etapa, com capturas de tela comparadas às imagens de `referencia/`.
5. No app do posto, conferir o widget em pelo menos três postos. Só abrir e ler páginas: **não gerar código promocional, não abastecer, não comprar**.
6. Devolver fonte, tema, rotação e animações do celular ao que eram.

Cuidados:

- `uiautomator dump` pode suspender serviços de acessibilidade enquanto roda. Para ver o widget, usar `adb exec-out screencap -p`.
- Se o serviço ficar parado após instalar, pedir ao usuário para desligar e ligar. Não alterar a configuração de acessibilidade por comando.
- Capturas podem ter dados pessoais: guardar fora do repositório e apagar no fim.
- O que depende de gente (TalkBack, conforto de uso, dois toques no posto) vira uma lista curta para o usuário confirmar.

Defeito encontrado: corrigir a causa, repetir a verificação e reinstalar.

## Encerramento

Apagar `docs/redesign/` **só se tudo isto for verdade**: todos os itens de `etapas.md` marcados, verificação completa passando, validação no celular sem defeito aberto e confirmações do usuário recebidas. Faltando qualquer uma, manter e dizer o que falta.

Antes de apagar, levar o que continua útil:

| Conteúdo | Destino |
| --- | --- |
| Tokens, componentes e regras visuais e de UX em vigor | `docs/design-system.md`, curto, apontando para os recursos do código |
| Formato e migração dos carros, arquitetura, restrições | `CLAUDE.md` |
| Funcionamento do widget e do leitor | `docs/overlay-maintenance.md` |
| Correções e remoções do catálogo | `docs/inmetro-pbev-data.md` |

Tirar do `CLAUDE.md` a seção "Redesign documents" e a referência a `dominio-e-dados.md` no fluxo de leitura. Fazer a remoção em um commit só dela, para ser fácil de recuperar. `docs/overlay-maintenance.md`, `docs/inmetro-pbev-data.md`, `README.md` e `AGENTS.md` **ficam**, atualizados.
