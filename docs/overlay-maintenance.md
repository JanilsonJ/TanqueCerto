# Manutenção das sobreposições

`FuelCalculatorAccessibilityService` é o adaptador Android para eventos de acessibilidade e `WindowManager`. O cálculo e a leitura de preços pertencem ao pacote `domain/`; mantenha decisões de negócio fora do serviço.

## Layout e tema

O serviço não é uma Activity. Infle `layout_fuel_result.xml` com `ContextThemeWrapper` e `R.style.Theme_TanqueCerto` para aplicar o tema Material. Ao modificar o layout, confira os IDs e tipos usados em `showResultCard()` e `render()`, inclusive a edição manual de preços, seleção do veículo e fechamento.

## Ciclo de vida e permissões

- As janelas usam `TYPE_ACCESSIBILITY_OVERLAY`: não precisam de `SYSTEM_ALERT_WINDOW`, só do serviço conectado. Trate falhas do `WindowManager`.
- O teclado cobre a parte de baixo da tela. Durante a edição manual o cartão vai para o topo e o recolhimento automático fica suspenso; ao calcular, o teclado é fechado.
- A leitura usa somente a janela do app monitorado (`flagRetrieveInteractiveWindows`), nunca as janelas do próprio serviço.
- Remova callbacks e views em `onDestroy()` e ao sair do app monitorado.
- A árvore de acessibilidade só deve ser percorrida depois da ação explícita no widget. Recicle cada nó filho obtido e a raiz conforme o ciclo de vida Android.
- Não registre nomes, textos de tela ou dados pessoais. `FUEL_PARSER` é reservado a diagnósticos locais: só com o registro detalhado ligado e só com preços. Falhas do serviço usam a etiqueta `TanqueCerto`.
- Para conferir comportamento visual, instale o APK em aparelho/emulador com o serviço de acessibilidade ativado. `adb shell am force-stop` desativa o serviço; após `adb install -r`, confira se ele voltou a ficar vinculado (`adb shell dumpsys accessibility`).

## Validação

Execute `.\gradlew.bat testDebugUnitTest` para regras puras e `.\gradlew.bat assembleDebug` para validar integração Android. Mudanças de layout e permissões ainda precisam de conferência em dispositivo.
