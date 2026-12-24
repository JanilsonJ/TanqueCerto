# Manutenção das sobreposições

`FuelCalculatorAccessibilityService` só liga o Android às peças de `overlay/`: recebe os eventos, decide se o botão aparece e lê a tela depois de um toque. O cálculo e a leitura de preços ficam em `domain/`.

## Bloqueio atual

O serviço está **fora do manifesto**, em um bloco comentado. O Play Protect impede instalar por navegador, mensageiro ou gerenciador de arquivos um app que só *declara* um serviço de acessibilidade, mesmo desligado ([orientação do Google](https://developers.google.com/android/play-protect/warning-dev-guidance)). O `adb install` não passa por essa checagem.

- O código, os textos, os recursos e os testes continuam no projeto. Sem a declaração, o Android nunca inicia o serviço.
- `AccessibilityAccess.status` pergunta ao Android se o serviço está declarado. Se não está, devolve `WidgetStatus.BLOCKED`, seja qual for a chave salva no aparelho.
- Bloqueado, o Início, o menu e as Configurações dizem isso, e tocar abre `WidgetBlockedSheet`. Os ajustes que só valem para o widget somem, e o Sobre descreve só a leitura de prints.
- **Reativar** é tirar o bloco do comentário em `AndroidManifest.xml`. Nada mais muda: as telas seguem o estado real.

O restante deste documento descreve a função ativa.

## Peças

| Classe | Responsabilidade |
|---|---|
| `AppWindows`, `WindowPackages` | De que app é cada janela, aprendido com os eventos, e a raiz da janela a ler |
| `FrontApp`, `Presence` | Qual app monitorado está na tela e se o botão deve aparecer |
| `AccessibilityTextReader` | Textos da árvore, na ordem e com a posição, para o `ScreenParser` |
| `FloatingButtonController`, `FloatingButtonView`, `HideTargetView`, `ButtonPlacement` | Botão flutuante: arrastar, encostar na borda e esconder |
| `ResultCardController`, `CardContainer`, `AutoClose` | Janela do cartão: abrir, fechar, teclado, voltar e recolhimento automático |
| `FuelWidgetView` e as views dos blocos, preços e campos | Desenho de cada estado |
| `CardSession`, `WidgetState` | Regras do cartão, sem Android, com testes na JVM |
| `OverlayWindow` | Parâmetros de janela, área útil e tema |
| `AppLaunch`, `AccessibilityFocus` | Abrir o cadastro sobre o Início, abrir o registro de abastecimento em tarefa própria (salvar devolve ao app do posto) e mover o foco do leitor de tela |

## Estados do cartão

`widgetState` decide, sem Android, e `FuelWidgetView` só desenha. `WidgetStateTest` confere esta tabela linha a linha.

O que a pessoa abriu vem antes de tudo: `Correcting` (corrigir preços) e `ChoosingCar` ("Qual veículo?"). Depois vale o **primeiro** que se aplica:

| # | Estado | Quando | Mostra |
| --- | --- | --- | --- |
| 1 | `NoPrices` | Nenhum preço, ou a leitura falhou (título próprio) | "Abra a página do posto que mostra os preços.", "Ler de novo" e "Digitar" |
| 2 | `SeveralPrices` | Preços diferentes do mesmo combustível do motor | "Qual preço você vai pagar?" e "Comparar" |
| 3 | `MissingPrice` | Falta o preço de um tipo que o motor usa | O campo que falta e o preço já conhecido. Com preços só de outros combustíveis, deixa trocar o veículo |
| 4 | `NoCar` | Sem veículo | A estimativa e "Cadastrar veículo e ver por km" |
| 5 | `MissingConsumption` | Veículo sem consumo de um tipo com preço | "Informar o consumo", que abre a edição |
| 6 | `SingleFuel` | Motor de um tipo só | O custo por km. Nenhum bloco fica preenchido: não há vencedor |
| 7 | `Tie` | Diferença menor que 1% | "Muda só R$ X por tanque" |
| 8 | `Winner` | Os demais casos | "Etanol compensa", "R$ X a menos por tanque" e o bloco do vencedor preenchido |

- **De 6 a 8** aparecem o veículo (tocar troca), um bloco por combustível (tocar corrige o preço), "Abasteci" e, no alto, "Ler de novo".
- **"Esse preço está bom?"** só em `Winner` e `SingleFuel`, com preço lido da tela e leituras que bastem.
- **Uma linha extra por vez,** nesta ordem: preço promocional em uso, com a troca pelo normal; "comparado com a aditivada", quando o posto não mostrou a comum; aviso da aditivada. `NoCar` só tem a primeira, e `SingleFuel` não tem a segunda.
- Entre o normal e o promocional, vale o menor até a pessoa trocar.

### Corrigir e trocar

- Na correção, campo vazio quer dizer que o posto não tem o combustível. Só o preço alterado passa a ser digitado.
- Todo preço aceito vira a última leitura na hora. "Ler de novo" cria outra sessão e descarta a correção.
- O X volta, na correção e na lista de veículos; nos outros estados, fecha. O voltar do Android só chega ao cartão quando há campo.
- Trocar de veículo vale também no app. Com um só na garagem, a lista oferece cadastrar outro.

### Fechar

Pelo X, ao sair do app do posto, ao apagar a tela ou depois de 15 segundos sem toque (`AutoClose`). O tempo não corre com campo aberto, dedo no cartão, leitor de tela ligado nem com "Fechar sozinho" desligado.

## Botão flutuante

- 56 dp. Ao soltar, encosta na lateral mais próxima e guarda o lado e a altura em proporção da área útil, para valer depois de girar.
- Ponto amarelo só sem nenhum veículo cadastrado.
- Arrastar mostra embaixo o alvo de ocultar. Solto nele, com vibração, o botão some **até a pessoa sair do app do posto**. O leitor de tela tem a mesma ação.
- Some com o cartão aberto e com a tela apagada.
- Ele pode cobrir um preço do app do posto. É uma escolha: dá para arrastar, e outra posição inicial cobriria outra coisa.

`frontApp` decide pela lista de janelas de aplicativo: cortina, teclado e vídeo flutuante não contam como sair do app, e em tela dividida basta o app monitorado estar visível. Sem dado para decidir, vale o que se sabia.

## Privacidade

- A árvore de acessibilidade só é percorrida depois de um toque no botão ou em "Ler de novo".
- Nenhum evento pode pedir a raiz de uma janela (`AccessibilityWindowInfo.getRoot` ou `rootInActiveWindow`). Antes do Android 13 a raiz vem com os descendentes, de qualquer app, e a chamada bloqueia o serviço por até 5 s. O pacote vem de `event.packageName` e `event.windowId`.
- Por isso, logo depois de o serviço conectar, o botão só aparece quando a janela do app monitorado emite o primeiro evento.
- `notificationTimeout` fica em 0: acima disso o Android junta eventos do mesmo tipo e pode descartar o único que identifica uma janela.
- O histórico de preços é gravado quando a sessão do cartão termina, não a cada leitura: só o que `CardSession.pricesFromScreen` devolve, sem preço digitado nem ambíguo. O que a pessoa corrigiu ou descartou não entra na média. A comparação (`PriceComparison`) é gravada no mesmo ponto, uma por sessão, e essa leva também os preços corrigidos, marcados como digitados.
- Não registre nomes, textos de tela ou dados pessoais. `FUEL_PARSER` é reservado a diagnósticos locais: só com o registro detalhado ligado e só com preços. Falhas do serviço usam a etiqueta `TanqueCerto`.

## Layout e tema

O serviço não é uma Activity. Infle sempre com o contexto de `themedForOverlay`, que aplica `Theme.TanqueCerto` e o tema escolhido.

- A escolha entre colunas e linhas é por medição (`FuelBlocksLayout`, `FuelBlockView`), nunca por largura ou fonte fixas.
- Em tela baixa (`widget_compact`, falso em `values-h480dp`), "Comparar" vai para o topo do cartão na correção e o texto de apoio sai, para caber acima do teclado.
- Os campos usam `IME_FLAG_NO_EXTRACT_UI`: deitado, o teclado em tela cheia esconderia o cartão.
- O cartão fica sempre no alto, porque os apps de posto mostram os preços embaixo. Ocupa no máximo 480 dp de largura e 60% da altura; o resto rola.

## Animações

O processo do serviço não tem tela em primeiro plano, e a One UI (visto no Galaxy S24+ com Android 17) para as animações que rodam dentro dele. O logcat mostra `Choreographer ... stop animation in background states`.

- Entrada e saída do cartão são animações de janela (`Animation.TanqueCerto.WidgetCard`), executadas pelo sistema. Não use `View.animate()` para isso: o cartão já abriu invisível, com a janela bloqueando os toques no app do posto.
- Nada pode depender de uma animação terminar para ficar visível ou no lugar. O encostar do botão na borda usa `ValueAnimator` e tem a posição final garantida por um `postDelayed` com a mesma duração.
- A sombra precisa caber na janela. `elevation` maior que a folga em volta aparece cortada.

A falha é intermitente. Depois de mexer nisso, confira no aparelho várias aberturas seguidas, não uma só.

## Ciclo de vida e permissões

- As janelas usam `TYPE_ACCESSIBILITY_OVERLAY`: não precisam de `SYSTEM_ALERT_WINDOW`, só do serviço conectado. Trate falhas do `WindowManager`.
- O cartão só aceita foco (e teclado) nos estados com campo. Enquanto aceita, no Android 11 ou mais novo a janela termina acima do teclado (`fitInsetsTypes`), e o recolhimento automático fica suspenso.
- A leitura usa somente a janela do app monitorado (`flagRetrieveInteractiveWindows`), nunca as janelas do próprio serviço.
- `onInterrupt` não remove nada: qualquer app pode provocá-lo, e o texto digitado se perderia.
- Remova callbacks e views em `onDestroy` e `onUnbind`, ao apagar a tela e ao sair do app monitorado.
- Para conferir o comportamento visual, instale o APK em aparelho ou emulador com o serviço ativado. `adb shell am force-stop` desativa o serviço; após `adb install -r`, confira se ele voltou a ficar vinculado (`adb shell dumpsys accessibility`).

## Validação

Execute `.\gradlew.bat testDebugUnitTest` para as regras puras e `.\gradlew.bat assembleDebug` para a integração Android. Mudanças de layout e permissões ainda precisam de conferência em aparelho.

Para copiar e devolver os dados do app num aparelho (build de depuração, com `run-as`):

- Faça o backup antes de mexer e compare o hash de cada arquivo depois de restaurar.
- No Windows, `adb exec-in` pode terminar sem erro e sem gravar o conteúdo. Use `adb shell -T "run-as com.tanquecerto.app sh -c 'cat > <arquivo>'"`; para binários, envie em base64 e decodifique no aparelho.
- O app guarda as preferências em memória. Depois de restaurar, reinicie o processo com `adb install -r`.

## Limites conhecidos

- Com o cartão aberto em tela dividida, pôr o cashback no app e depois digitar lá outros preços faz o cartão regravar a leitura dele sem o cashback. Corrigir um preço no cartão depois do cashback deixa duas linhas no histórico.
- Com o celular deitado e o teclado aberto, a base dos campos de correção pode ficar cortada.
- Em um teste, o cartão não achou os preços de uma página aberta no Chrome. A causa não foi apurada.

## Widget da tela inicial

É outro widget, em `launcherwidget/`, sem relação com o serviço: não lê nada e responde com o veículo em uso e a última leitura.

| Estado (`LauncherWidgetState`) | Mostra | O toque abre |
| --- | --- | --- |
| `NoVehicle` | "Nenhum carro cadastrado" | O cadastro |
| `MissingConsumption` | O consumo que falta | A edição do consumo |
| `MissingPrice` | O preço que falta: o da gasolina no flex, o do combustível nos demais | Os campos de preço |
| `EthanolLimit` (flex) | "Etanol vale até R$ X", com o preço da gasolina usado | Os campos de preço |
| `RunningCost` (um tipo só) | O custo por km | Os campos de preço |

- Usa o preço da bomba, sem o cashback, que é do posto da última leitura.
- A data é sempre absoluta: ninguém redesenha o widget à meia-noite, e "hoje" viraria mentira.
- `LauncherWidgetUpdater` redesenha quando o veículo ou a última leitura mudam; não há atualização periódica.
- O toque passa por `LauncherWidgetTapActivity`, sem tela, que só na hora sabe o que está aberto: com algo pela metade no app, os campos abrem por cima, sem fechar nada (`OutsideLaunch.kt`).
