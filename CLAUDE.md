# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

@AGENTS.md

The import above covers build/install commands, code style, commit format and privacy rules. This file adds what is not there.

## Commands

```powershell
# Single test class / single test method
.\gradlew.bat testDebugUnitTest --tests "com.tanquecerto.app.FuelCalculatorTest"
.\gradlew.bat testDebugUnitTest --tests "com.tanquecerto.app.ScreenParserTest.parsesBrazilianCurrencyAndFuelLabels"

# Android lint (no ktlint/detekt configured)
.\gradlew.bat lintDebug
```

- The `FUEL_PARSER` logcat tag shows parsed prices and read failures only when detailed logging is enabled in the app's settings screen (`SettingsStore.detailedLogging`).
- Gradle prints deprecation warnings about `android.builtInKotlin=false` / `android.newDsl=false` on every build. They are expected: `gradle.properties` opts out of the AGP 9 defaults because the project still applies the `org.jetbrains.kotlin.android` plugin.

## Architecture

The repo is named FuelFloat, but the app is TanqueCerto (`com.tanquecerto.app`). UI text is Brazilian Portuguese. It is a single module of plain `Activity` classes with view binding: no Compose, ViewModel, DI, coroutines or database. Background work uses executors plus `runOnUiThread`.

### Price reading flow

1. `FuelCalculatorAccessibilityService.onAccessibilityEvent` shows the floating button when the foreground package was selected by the user or starts with `POSTOAKI_PACKAGE_PREFIX` (always monitored, even with nothing selected). Events from the app itself and from enabled keyboards are ignored so that the overlay does not disappear while the user edits prices.
2. Only a tap on the button walks the accessibility tree. This is a privacy guarantee stated in the README; do not read the screen from event callbacks.
3. The flattened texts go to `ScreenParser.parse`, which is order-dependent: a fuel label sets the "current" fuel, and later prices without their own label are assigned to it. Prices need exactly two decimal places.
4. `FuelCalculator.recommend` compares prices using the selected vehicle's consumption, not a fixed 70% rule. Diesel is parsed but never recommended.
5. The result card renders the recommendation and allows manual price edits and cycling through vehicles.

`FuelRecommendation.fuel` is a display string that the service also matches on (`"ETANOL COMPENSA"`, `"GASOLINA ADITIVADA"`, ...) to pick the winning price and color, and that the tests assert. Changing the wording requires updating `FuelDomain.kt`, the service's `render()` and the tests together.

`FuelDomain.kt` must stay free of Android dependencies: the unit tests run on the plain JVM without Robolectric.

### Activation

Accessibility is the only special permission. `OnboardingActivity` holds the disclosure and consent that Google Play requires before opening system settings; keep it in sync with what the service actually does. `AccessibilityAccess.isStalled` covers the state where the toggle is on but the service is not bound.

### Persistence

The activities and the service share state only through `SharedPreferences`, in two files:

- `fuel_float_preferences`: monitored packages and vehicles (`VehicleStore`).
- `tanquecerto_settings`: widget and calculation settings (`SettingsStore`).

`VehicleStore` stores one vehicle per line as positional `|`-separated fields with URL-encoded text. When adding a field, append it at the end, read it with `getOrNull`, and raise the upper bound of the accepted size range in `decode`; otherwise saved vehicles are silently dropped.

Vehicle photos are copied to `filesDir/vehicle_images` and referenced by `localImagePath`. `imageUrl` is a legacy field kept only for the positional storage format. The app has no `INTERNET` permission and should not regain it without need: accessibility plus network matches the risk profile banking apps block.

### Planned redesign

`docs/redesign/README.md` is the entry point for a full rewrite of the UI, widget, parsing rules and vehicle storage. Read it before changing any of those areas; progress is tracked by the checkboxes in `docs/redesign/etapas.md`. The architecture described above is the current code, not the target.

### Further reading

- Before changing the overlay: `docs/overlay-maintenance.md` (themed inflation, view cleanup, node recycling).
- Before changing `inmetro_veiculos.json`: `docs/inmetro-pbev-data.md` (source and format). `InmetroRepository` silently discards invalid entries, so check that new ones actually load.
