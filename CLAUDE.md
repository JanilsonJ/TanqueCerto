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

- The `FUEL_PARSER` logcat tag shows parsed prices only when detailed logging is enabled on the About screen, after seven taps on the version (`SettingsStore.detailedLogging`). Failures are logged under the `TanqueCerto` tag regardless of that setting.
- Kotlin comes from AGP itself (built-in Kotlin); do not reapply the `org.jetbrains.kotlin.android` plugin. Room generates code with KSP and its schemas go to `app/schemas/`, committed. Tests, lint and build run in parallel and cached: call them in a single Gradle command.

## Architecture

The app is TanqueCerto (`com.tanquecerto.app`), formerly FuelFloat. Two legacy names must stay: the `FuelCalculatorAccessibilityService` class (Android stores the activation by that name) and the `fuel_float_preferences` file (renaming it loses the saved vehicles). UI text is Brazilian Portuguese. It is a single module with view binding: no Compose, ViewModel, DI or coroutines. Room is used only for the refuel and price history. Background work uses executors plus `runOnUiThread`.

`ui/main/MainActivity` hosts three fragments (`ui/home`, `ui/garage`, `ui/settings`), created once and switched with show/hide. The vehicle form (`ui/vehicle`), monitored apps (`ui/apps`), activation (`ui/onboarding`), the trip calculator (`ui/trip`) and About (`ui/about`) are separate activities. Each screen builds an immutable state with a pure, tested function and draws it in one place. Shared components live in `ui/common`; the floating button and result card live in `overlay/`.

The manifest keeps an `activity-alias` named `.MainActivity` as the launcher entry so that existing home screen shortcuts survive; do not remove or rename it.

### Price reading flow

1. `FuelCalculatorAccessibilityService.onAccessibilityEvent` decides, from the application windows in front, whether to show the floating button: a package selected by the user or starting with `POSTOAKI_PACKAGE_PREFIX` (always monitored, even with nothing selected). Events never request a window root (before Android 13 that prefetches content); the package of each window is learned from the events (`overlay/WindowPackages`).
2. Only a tap on the button (or "Ler de novo") walks the accessibility tree, in `overlay/AccessibilityTextReader`. This is a privacy guarantee stated in the README; do not read the screen from event callbacks.
3. The flattened texts go to `domain/ScreenParser.parse`, which is order-dependent: each fuel label opens a quote that takes up to two prices (normal and promotional). Prices need two or three decimal places and must be alone in their text apart from price words. The rules are in `docs/redesign/dominio-e-dados.md`.
4. `domain/FuelComparator.compare` compares cost per km with the selected vehicle's consumption, not a fixed 70% rule (that one is only the estimate shown without a car). Diesel and GNV are discarded by the parser.
5. `overlay/CardSession` (one per reading) and `widgetState` are pure and decide what the card shows; `FuelWidgetView` only draws it. Prices read or typed are saved by `LastReadingStore`; the screen text never is.

`Comparison` is a sealed type: decide with an exhaustive `when` over it, never by matching display text. The domain carries no screen text; each screen picks its words from `strings.xml` and formats numbers with `ui/common/Formatters`.

`domain/history` holds the refuel rules (amounts, real consumption, savings, monthly summary, price level, detour, gasoline reminder); invalid values are refused by the constructors.

The `domain/` package and the pure classes in `data/` must stay free of Android dependencies: the unit tests run on the plain JVM without Robolectric.

### Activation

Accessibility is the only special permission. `OnboardingActivity` holds the disclosure and consent that Google Play requires before opening system settings; keep it in sync with what the service actually does. `AccessibilityAccess.isStalled` covers the state where the toggle is on but the service is not bound.

### Persistence

The activities and the service share settings through `SharedPreferences`, in three files:

- `fuel_float_preferences`: monitored packages and vehicles (`VehicleStore`).
- `tanquecerto_settings`: widget and calculation settings (`SettingsStore`).
- `tanquecerto_last_reading`: last compared prices, time, app package and source (`LastReadingStore`).

The history (refuels and prices read from the screen) lives in the Room database `tanquecerto_history`. `data/history/HistoryRepository` is its only door: call it on the main thread, get a `HistoryResult` back on it, and cancel the returned `Subscription` in `onDestroyView`. Changing a table requires a new version, a migration and the exported schema in `app/schemas/`; there is no destructive fallback on purpose. Instrumented tests run with `adb install` plus `adb shell am instrument -w com.tanquecerto.app.test/androidx.test.runner.AndroidJUnitRunner`; `connectedDebugAndroidTest` may uninstall the app and erase its data.

`VehicleStore` stores one vehicle per line; `VehicleCodec` maps it to positional `|`-separated fields with URL-encoded text. When adding a field, append it at the end and read it with `getOrNull`; reserved positions stay in place. Unreadable lines are preserved on rewrite.

Vehicle photos are copied to `filesDir/vehicle_images` and referenced by `Vehicle.photoPath`. `VehicleStore` deletes a saved photo only after writing; `VehicleImages` keeps photos chosen in the form and not yet saved in `vehicle_images/pending/`. The app has no `INTERNET` permission and should not regain it without need: accessibility plus network matches the risk profile banking apps block.

### Redesign documents

`docs/redesign/` is the specification the current UI, widget, parsing rules and storage were built from. All stages are implemented; it stays until the remaining device checks and user confirmations listed in `docs/redesign/etapas.md` are done. Where it disagrees with the code, check the code.

### Further reading

- Before changing the overlay: `docs/overlay-maintenance.md` (themed inflation, view cleanup, node recycling, window animations only: in-process ones can be stopped by the system and left the card invisible).
- Before changing `inmetro_veiculos.json`: `docs/inmetro-pbev-data.md` (source and format). `CatalogParser` reports rejected records and `CatalogFileTest` fails on any.
