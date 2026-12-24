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
- `checkNoNetworkPermission<Variant>` runs in every `assemble` and fails if a library brings `INTERNET` or `ACCESS_NETWORK_STATE` back (ML Kit declares both; the manifest removes them).
- Debug and release are signed with the same key when `tanquecerto.signing.*` exists in the user's own `gradle.properties`, so either installs over the other without losing data. Without it, release is unsigned and debug uses the default key. The key is not in the repository, and losing it means an installed app can only be replaced by uninstalling, which erases its data.
- Kotlin comes from AGP itself (built-in Kotlin); do not reapply the `org.jetbrains.kotlin.android` plugin. Room generates code with KSP and its schemas go to `app/schemas/`, committed. Tests, lint and build run in parallel and cached: call them in a single Gradle command.

## Architecture

The app is TanqueCerto (`com.tanquecerto.app`), formerly FuelFloat. Two legacy names must stay: the `FuelCalculatorAccessibilityService` class (Android stores the activation by that name) and the `fuel_float_preferences` file (renaming it loses the saved vehicles). UI text is Brazilian Portuguese. It is a single module with view binding: no Compose, ViewModel, DI or coroutines. Room is used only for the refuel, price and comparison history, and ML Kit only to read a screenshot. Background work uses executors plus `runOnUiThread`.

The price result (`ui/result`) and the price history (`ui/history`) are separate activities. `ui/main/MainActivity` hosts three fragments (`ui/home`, `ui/expenses`, `ui/garage`), created once and switched with show/hide; their header button opens `HeaderMenu`, wired by `HeaderMenuHost`. Home never shows a price: the answer lives in `ui/result`, and typed prices enter through `ui/home/CompareSheet`, which only reports that it finished and lets its opener decide what comes next. Garage shows the measured consumption of the vehicle in use (`ConsumptionBlock`); Expenses is about money only. `ui/settings/SettingsActivity` hosts the settings. The vehicle form (`ui/vehicle`), the refuel form (`RefuelActivity`, in `ui/expenses`), screenshot reading (`ui/screenshot`), import (`ui/backup`), monitored apps (`ui/apps`), activation (`ui/onboarding`), the trip calculator (`ui/trip`) and About (`ui/about`) are separate activities. Each screen builds an immutable state with a pure, tested function and draws it in one place. Shared components live in `ui/common` (`docs/design-system.md`); the floating button and result card live in `overlay/`; the home screen widget, in `launcherwidget/`.

No word or number may be split or cut, even at 200% font scale or 320 dp: text beside other content uses `FittingTextView` (or `fitWords`), and layouts pick columns or rows by measuring words (`LayoutFit`, `EqualColumnsLayout`, `TrailingValueLayout`), never by a fixed width or font scale.

The manifest keeps an `activity-alias` named `.MainActivity` as the launcher entry so that existing home screen shortcuts survive; do not remove or rename it.

### Price reading flow

1. `FuelCalculatorAccessibilityService.onAccessibilityEvent` decides, from the application windows in front, whether to show the floating button: a package selected by the user or starting with `POSTOAKI_PACKAGE_PREFIX` (always monitored, even with nothing selected). Events never request a window root (before Android 13 that prefetches content); the package of each window is learned from the events (`overlay/WindowPackages`).
2. Only a tap on the button (or "Ler de novo") walks the accessibility tree, in `overlay/AccessibilityTextReader`. This is a privacy guarantee stated in the README; do not read the screen from event callbacks.
3. The texts, with their bounds, go to `domain/ScreenParser.parse`; the steps live in `domain/reading`. It reads the screen by order and by position and reconciles both; without usable positions, order alone decides. When in doubt the price is dropped: a wrong price is worse than none. The rules are in `docs/dominio-e-leitor.md`, and the screens for the tests, real and synthetic, in `app/src/test/resources/screens/` (`docs/colecao-de-telas.md`).
4. `domain/FuelComparator.compare` compares cost per km with the selected vehicle's consumption, not a fixed 70% rule (that one is only the estimate shown without a car). Cashback per liter enters the comparison (`FuelPrices.net`), but every screen shows the pump price. Regular diesel and S10 never replace each other, because the choice depends on the engine: they are shown without a winner. GNV is discarded by the parser.
5. `overlay/CardSession` (one per reading) and `widgetState` are pure and decide what the card shows (states and their order in `docs/overlay-maintenance.md`); `FuelWidgetView` only draws it. Prices read or typed are saved by `LastReadingStore`; the screen text never is. When a card session ends, the prices that came from the screen and are not ambiguous (`CardSession.pricesFromScreen`) also go to `price_readings`, which feeds the per-app average; typed ones and screenshots never go there. Every comparison (screen, typed or screenshot) goes to the separate comparison history (`PriceComparison`), one per card session; the same reading, or a repeat of the latest one on the same day, updates the existing record. Both are deleted after 180 days, and a date more than one day ahead is not trusted.

A screenshot shared with the app or picked by the user takes another path: `ScreenshotReader` (ML Kit with the bundled model, initialized only there, never at process start) and `domain/ScreenshotParser`. The user always checks the prices before they are saved.

`Comparison` is a sealed type: decide with an exhaustive `when` over it, never by matching display text. The domain carries no screen text; each screen picks its words from `strings.xml` and formats numbers with `ui/common/Formatters`.

`domain/history` holds the refuel and price rules (amounts, real consumption, savings, monthly summary, price level, comparisons and their trend, detour, gasoline reminder); invalid values are refused by the constructors.

The `domain/` package and the pure classes in `data/` must stay free of Android dependencies: the unit tests run on the plain JVM without Robolectric.

### Activation

Accessibility is the only special permission. `OnboardingActivity` holds the disclosure and consent that Google Play requires before opening system settings; keep it, and the About screen, in sync with what the service actually does and what is stored. `WidgetStatus.STALLED` covers the state where the toggle is on but the service is not bound.

**The service is currently blocked on purpose:** its `<service>` block is commented out in the manifest, because Play Protect refuses to sideload an APK that merely declares an accessibility service. The code, resources and tests stay and must keep working; `AccessibilityAccess` detects the missing declaration and reports `WidgetStatus.BLOCKED`, which the screens show and explain (`WidgetBlockedSheet`). Do not declare the service again, nor delete its code as unused, unless asked. See `docs/overlay-maintenance.md`.

### Persistence

The activities and the service share settings through `SharedPreferences`, in three files:

- `fuel_float_preferences`: monitored packages (`MonitoredAppsStore`), vehicles (`VehicleStore`) and the mark of an unfinished restore (`pending_history`).
- `tanquecerto_settings`: widget and calculation settings, the theme, and the dismissed gasoline reminder of each vehicle (`SettingsStore`).
- `tanquecerto_last_reading`: last compared prices, cashback, time, app package and source (`LastReadingStore`).

The history (refuels, prices read from the screen and price comparisons) lives in the Room database `tanquecerto_history`. `data/history/HistoryRepository` is its only door: call it on the main thread, get a `HistoryResult` back on it, and cancel the returned `Subscription` when the view goes away (`onDestroyView` in a fragment, `onDestroy` in an activity). Observers (`observe*`) are usually started in `onStart` and cancelled in `onStop`. A write already under way finishes anyway. Changing a table requires a new version, a migration and the exported schema in `app/schemas/`; there is no destructive fallback on purpose. Instrumented tests run with `adb install` plus `adb shell am instrument -w com.tanquecerto.app.test/androidx.test.runner.AndroidJUnitRunner`; `connectedDebugAndroidTest` may uninstall the app and erase its data.

Backup (`domain/backup`, `data/backup`) is a versioned JSON file without a password. The decoder treats the file as hostile: sizes, ranges and ids are checked, and nothing is written before the user confirms. `BackupImporter` writes in an order that keeps the old data if anything fails; `BackupImporter.resumeInterrupted` must run in `TanqueCertoApp.onCreate` before any other use of the history. A new persisted setting needs an explicit decision: add it to the backup, or leave it out and say why in `SettingsStore.userSettings`. The last reading stays out on purpose.

`VehicleStore` stores one vehicle per line; `VehicleCodec` maps it to positional `|`-separated fields with URL-encoded text. When adding a field, append it at the end and read it with `getOrNull`; reserved positions stay in place. Unreadable lines are preserved on rewrite.

Vehicle photos are copied to `filesDir/vehicle_images` and referenced by `Vehicle.photoPath`. `VehicleStore` deletes a saved photo only after writing; `VehicleImages` keeps photos chosen in the form and not yet saved in `vehicle_images/pending/`, and those of an unfinished restore in `vehicle_images/staged/`. The app has no `INTERNET` permission and should not regain it without need: accessibility plus network matches the risk profile banking apps block.

### Further reading

- Before changing a screen or a component: `docs/design-system.md` (colors, type, sizes, components, motion, UX and accessibility rules).
- Before changing calculation, screen reading, storage, history or backup: `docs/dominio-e-leitor.md`. These documents describe the app as it is: a change in behavior updates them in the same commit.
- Before changing the overlay or the home screen widget: `docs/overlay-maintenance.md` (card states, privacy, themed inflation, view cleanup, window animations only: in-process ones can be stopped by the system and left the card invisible).
- Before changing `inmetro_veiculos.json`: `docs/inmetro-pbev-data.md` (source and format). `CatalogParser` reports rejected records and `CatalogFileTest` fails on any.
- The project is a finished portfolio piece (version 0.4), never published. What was not checked on a device is in the README, under "Limitações".
