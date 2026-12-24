# Repository Guidelines

## Project Structure & Module Organization

TanqueCerto is a native Android app written in Kotlin. App code lives in `app/src/main/java/com/tanquecerto/app/`: `FuelCalculatorAccessibilityService.kt` handles accessibility events and app presence; `overlay/` holds the floating button, result card and screen reading; `launcherwidget/` holds the home screen widget; `ui/` holds the screens (`main`, `home`, `result`, `history`, `expenses`, `garage`, `settings`, `vehicle`, `trip`, `screenshot`, `backup`, `apps`, `onboarding`, `about`) and shared components (`common`); `domain/` and `data/` hold rules and persistence. Android resources are under `app/src/main/res/`. The manifest is `app/src/main/AndroidManifest.xml`. Gradle configuration is in the root and `app/` Kotlin DSL files. JVM tests live in `app/src/test/java/com/tanquecerto/app/`, and on-device tests in `app/src/androidTest/`. Debug-only tools, such as the component catalog and the screen sampler, live in `app/src/debug/`. Rules and design decisions are documented in `docs/`, in Brazilian Portuguese.

## Build, Test, and Development Commands

- `.\gradlew.bat assembleDebug` — builds the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.
- `.\gradlew.bat testDebugUnitTest` — runs the local JVM unit tests.
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` — installs or updates the app on a connected device.
- `adb logcat -s FUEL_PARSER` — shows the parsed prices while testing, only after enabling detailed logging in the app (About screen, seven taps on the version).

Use JDK 17 and an installed Android SDK. Keep machine-specific SDK paths in ignored `local.properties`; do not commit it.

## Coding Style & Naming Conventions

Use Kotlin and Android XML views; keep UI in XML layouts and service/platform integration in Kotlin. Follow the existing four-space Kotlin indentation and standard Kotlin naming: `UpperCamelCase` for classes, `lowerCamelCase` for functions and properties, and uppercase constants. Name layouts and resource IDs in `snake_case` and `lowerCamelCase`, respectively. Keep fuel calculation rules in `domain/FuelComparator` and `domain/history`, and screen extraction in `domain/ScreenParser` and `domain/reading` rather than embedding them in view callbacks.

## Testing Guidelines

For changes to parsing or recommendation logic, add focused JVM tests under `app/src/test/java/com/tanquecerto/app/` and run `testDebugUnitTest`. For overlay, accessibility, or layout changes, build with `assembleDebug` and verify on an Android device with the required permissions enabled.

## Commit & Pull Request Guidelines

The existing history uses a conventional type prefix. Continue with concise messages like `fix: corrige leitura de preços decimais` or `feat: permite selecionar apps monitorados`. Pull requests should explain the behavior change, note device or permission requirements, list build/test commands run, and include screenshots for visible UI changes.

## Security & Configuration Tips

Accessibility can read on-screen content. Keep screen text and package names out of external services; use the `FUEL_PARSER` log only for local debugging. A backup file has the user's vehicles, photos and history: never commit a real one. Do not commit signing keys, local SDK configuration, generated APKs, or build output.
