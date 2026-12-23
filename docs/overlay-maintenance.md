# Manutenção das sobreposições

`FuelCalculatorAccessibilityService` só liga o Android às peças de `overlay/`: recebe os eventos, decide se o botão aparece e lê a tela depois de um toque. O cálculo e a leitura de preços ficam em `domain/`.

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
