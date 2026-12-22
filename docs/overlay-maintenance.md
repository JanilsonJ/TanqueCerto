# Manutenção das sobreposições

`FuelCalculatorAccessibilityService` só liga o Android às peças de `overlay/`: recebe os eventos, decide se o botão aparece e lê a tela depois de um toque. O cálculo e a leitura de preços ficam em `domain/`.

## Peças

| Classe | Responsabilidade |
|---|---|
| `AppWindows`, `WindowPackages` | De que app é cada janela, aprendido com os eventos, e a raiz da janela a ler |
| `FrontApp`, `Presence` | Qual app monitorado está na tela e se o botão deve aparecer |
| `AccessibilityTextReader` | Textos da árvore, na ordem, para o `ScreenParser` |
| `FloatingButtonController`, `FloatingButtonView`, `HideTargetView`, `ButtonPlacement` | Botão flutuante: arrastar, encostar na borda e esconder |
| `ResultCardController`, `CardContainer`, `AutoClose` | Janela do cartão: abrir, fechar, teclado, voltar e recolhimento automático |
| `FuelWidgetView` e as views dos blocos, preços e campos | Desenho de cada estado |
| `CardSession`, `WidgetState` | Regras do cartão, sem Android, com testes na JVM |
| `OverlayWindow` | Parâmetros de janela, área útil e tema |
| `AppLaunch`, `AccessibilityFocus` | Abrir o cadastro sobre o Início e mover o foco do leitor de tela |

## Privacidade

- A árvore de acessibilidade só é percorrida depois de um toque no botão ou em "Ler de novo".
- Nenhum evento pode pedir a raiz de uma janela (`AccessibilityWindowInfo.getRoot` ou `rootInActiveWindow`). Antes do Android 13 a raiz vem com os descendentes, de qualquer app, e a chamada bloqueia o serviço por até 5 s. O pacote vem de `event.packageName` e `event.windowId`.
- Por isso, logo depois de o serviço conectar, o botão só aparece quando a janela do app monitorado emite o primeiro evento.
- `notificationTimeout` fica em 0: acima disso o Android junta eventos do mesmo tipo e pode descartar o único que identifica uma janela.
- Não registre nomes, textos de tela ou dados pessoais. `FUEL_PARSER` é reservado a diagnósticos locais: só com o registro detalhado ligado e só com preços. Falhas do serviço usam a etiqueta `TanqueCerto`.

## Layout e tema

O serviço não é uma Activity. Infle sempre com o contexto de `themedForOverlay`, que aplica `Theme.TanqueCerto` e o tema escolhido.

- A escolha entre colunas e linhas é por medição (`FuelBlocksLayout`, `FuelBlockView`), nunca por largura ou fonte fixas.
- Em tela baixa (`widget_compact`, falso em `values-h480dp`), "Comparar" vai para o topo do cartão na correção e o texto de apoio sai, para caber acima do teclado.
- Os campos usam `IME_FLAG_NO_EXTRACT_UI`: deitado, o teclado em tela cheia esconderia o cartão.

## Ciclo de vida e permissões

- As janelas usam `TYPE_ACCESSIBILITY_OVERLAY`: não precisam de `SYSTEM_ALERT_WINDOW`, só do serviço conectado. Trate falhas do `WindowManager`.
- O cartão só aceita foco (e teclado) nos estados com campo. Enquanto aceita, no Android 11 ou mais novo a janela termina acima do teclado (`fitInsetsTypes`), e o recolhimento automático fica suspenso.
- A leitura usa somente a janela do app monitorado (`flagRetrieveInteractiveWindows`), nunca as janelas do próprio serviço.
- `onInterrupt` não remove nada: qualquer app pode provocá-lo, e o texto digitado se perderia.
- Remova callbacks e views em `onDestroy` e `onUnbind`, ao apagar a tela e ao sair do app monitorado.
- Para conferir o comportamento visual, instale o APK em aparelho ou emulador com o serviço ativado. `adb shell am force-stop` desativa o serviço; após `adb install -r`, confira se ele voltou a ficar vinculado (`adb shell dumpsys accessibility`).

## Validação

Execute `.\gradlew.bat testDebugUnitTest` para as regras puras e `.\gradlew.bat assembleDebug` para a integração Android. Mudanças de layout e permissões ainda precisam de conferência em aparelho.
