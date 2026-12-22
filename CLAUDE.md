# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

@AGENTS.md

The import above covers build/install commands, code style, commit format and privacy rules. This file adds what is not there.

## Commands

```powershell
# Single test class / single test method
.\gradlew.bat testDebugUnitTest --tests "com.tanquecerto.app.domain.FuelComparatorTest"
.\gradlew.bat testDebugUnitTest --tests "com.tanquecerto.app.domain.ScreenParserTest.firstRealStation"

# Android lint (no ktlint/detekt configured)
.\gradlew.bat lintDebug
```

- The `FUEL_PARSER` logcat tag shows parsed prices and read failures only when detailed logging is enabled in the app's settings screen (`SettingsStore.detailedLogging`).
- Gradle prints deprecation warnings about `android.builtInKotlin=false` / `android.newDsl=false` on every build. They are expected: `gradle.properties` opts out of the AGP 9 defaults because the project still applies the `org.jetbrains.kotlin.android` plugin.

## Architecture

The repo is named FuelFloat, but the app is TanqueCerto (`com.tanquecerto.app`). UI text is Brazilian Portuguese. It is a single module of plain `Activity` classes with view binding: no Compose, ViewModel, DI, coroutines or database. Background work uses executors plus `runOnUiThread`.

### Price reading flow

1. `FuelCalculatorAccessibilityService.onAccessibilityEvent` decides, from the application windows in front, whether to show the floating button: a package selected by the user or starting with `POSTOAKI_PACKAGE_PREFIX` (always monitored, even with nothing selected). Events never request a window root (before Android 13 that prefetches content); the package of each window is learned from the events (`overlay/WindowPackages`).
2. Only a tap on the button (or "Ler de novo") walks the accessibility tree, in `overlay/AccessibilityTextReader`. This is a privacy guarantee stated in the README; do not read the screen from event callbacks.
3. The flattened texts go to `domain/ScreenParser.parse`, which is order-dependent: each fuel label opens a quote that takes up to two prices (normal and promotional). Prices need two or three decimal places and must be alone in their text apart from price words. The rules are in `docs/redesign/dominio-e-dados.md`.
4. `domain/FuelComparator.compare` compares cost per km with the selected vehicle's consumption, not a fixed 70% rule (that one is only the estimate shown without a car). Diesel and GNV are discarded by the parser.
5. `overlay/CardSession` (one per reading) and `widgetState` are pure and decide what the card shows; `FuelWidgetView` only draws it. Prices read or typed are saved by `LastReadingStore`; the screen text never is.

`Comparison` is a sealed type: decide with an exhaustive `when` over it, never by matching display text. The domain carries no screen text; each screen picks its words from `strings.xml` and formats numbers with `ui/common/Formatters`.

The `domain/` package and the pure classes in `data/` must stay free of Android dependencies: the unit tests run on the plain JVM without Robolectric.

### Activation

Accessibility is the only special permission. `OnboardingActivity` holds the disclosure and consent that Google Play requires before opening system settings; keep it in sync with what the service actually does. `AccessibilityAccess.isStalled` covers the state where the toggle is on but the service is not bound.

### Persistence

The activities and the service share state only through `SharedPreferences`, in three files:

- `fuel_float_preferences`: monitored packages and vehicles (`VehicleStore`).
- `tanquecerto_settings`: widget and calculation settings (`SettingsStore`).
- `tanquecerto_last_reading`: last compared prices, time, app package and source (`LastReadingStore`).

`VehicleStore` stores one vehicle per line; `VehicleCodec` maps it to positional `|`-separated fields with URL-encoded text. When adding a field, append it at the end and read it with `getOrNull`; reserved positions stay in place. Unreadable lines are preserved on rewrite.

Vehicle photos are copied to `filesDir/vehicle_images` and referenced by `Vehicle.photoPath`. `VehicleStore` deletes a saved photo only after writing; `VehicleImages` keeps photos chosen in the form and not yet saved in `vehicle_images/pending/`. The app has no `INTERNET` permission and should not regain it without need: accessibility plus network matches the risk profile banking apps block.

### Planned redesign

`docs/redesign/README.md` is the entry point for a full rewrite of the UI, widget, parsing rules and vehicle storage. Read it before changing any of those areas; progress is tracked by the checkboxes in `docs/redesign/etapas.md`. The architecture described above is the current code, not the target.

### Further reading

- Before changing the overlay: `docs/overlay-maintenance.md` (themed inflation, view cleanup, node recycling).
- Before changing `inmetro_veiculos.json`: `docs/inmetro-pbev-data.md` (source and format). `CatalogParser` reports rejected records and `CatalogFileTest` fails on any.
