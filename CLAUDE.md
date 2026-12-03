# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project state

Single-module Android app (`:app`) for the ESCOM "Desarrollo de Aplicaciones Móviles Nativas" final project: an event organizer ("Organizador de Eventos"). Package / applicationId is `com.richi_mc.proyectodamn`. UI text, identifiers and comments are in Spanish — keep new code consistent with that.

Current stage: **final delivery in progress**. Events persist locally in SQLite (`data/BaseDatos.kt` = `SQLiteOpenHelper`, version 3, single shared instance via `BaseDatos.obtener(context)`; tables `eventos` and `tipos_evento`; dates stored ISO `yyyy-MM-dd`, times `HH:mm`, enums by `name`; nullable `latitud`/`longitud` columns since v3). `data/EventoRepositorio.kt` and `data/TipoEventoRepositorio.kt` are singletons with blocking CRUD/queries. Inicio shows two sections (today / next 4 days), Añadir saves events with date/time pickers, category chips generated from `tipos_evento` and the system contact picker (`ActivityResultContracts.PickContact`, no `READ_CONTACTS` permission needed), Consultar runs day/range/month/year queries with category filter (also from `tipos_evento`), text search, update and delete, Calendario is a custom 42-cell month grid (`ui/calendario/Mes.kt`, `ui/adapters/DiaCalendarioAdapter.kt`) with a dot on days that have events, and Configuración adds/deletes/resets event types (deleting a type never touches events that use it).

Reminders: `notificaciones/Recordatorios.kt` schedules exact alarms (`AlarmManager`, `USE_EXACT_ALARM`; request code and notification id = event id). `EventoRepositorio.insertar/actualizar/eliminar` schedule or cancel them automatically, so fragments don't deal with alarms. `ReceptorRecordatorio` posts the notification with the `res/layout/notification_evento.xml` RemoteViews; `ReceptorArranque` reschedules on boot / app update / time change. `MainActivity` creates the channel and asks for `POST_NOTIFICATIONS`.

Map: osmdroid (OpenStreetMap, no API key). `ui/mapa/Mapa.kt` has `escucharUbicacion { dir, lat, lng -> }` (register in `onViewCreated`, survives rotation), `elegirUbicacion(...)` and `verUbicacion(evento)`; `ui/mapa/SelectorUbicacionDialog.kt` is the full-screen pick/view dialog. Addresses come from `android.location.Geocoder` (falls back to "lat, lng"). Coordinates are dropped if the user edits the location text by hand.

Backup/restore: `data/Respaldos.kt` copies the whole SQLite file to/from a document chosen with the system file picker (SAF: `CreateDocument`/`OpenDocument`; Drive and Dropbox appear there as providers). Restore validates header, `eventos` table, `quick_check` and `user_version <= BaseDatos.VERSION`, cancels current alarms, closes `BaseDatos`, swaps the file and calls `Recordatorios.reprogramarTodos` (older backups migrate through `onUpgrade`). The list of backups made on this phone lives in SharedPreferences (`data/HistorialRespaldos.kt`), not in the DB, because restore replaces the DB.

Any future schema change must bump `BaseDatos.VERSION` with an `onUpgrade` step: backups from older versions rely on it.

Fragments touch the DB only through `Fragment.enSegundoPlano({ repoCall() }) { result -> ... }` in `ui/Dialogos.kt` (runs on `Dispatchers.IO`, delivers on the view lifecycle). The same file has the shared date/time pickers, contact-name lookup and the event detail bottom sheet. For event types use `Fragment.enSegundoPlanoTipos` in `ui/Tipos.kt`. New strings for each feature live in their own `values/strings_<feature>.xml` file (`strings_notificaciones.xml`, `strings_calendario.xml`, `strings_tipos.xml`, `strings_mapa.xml`, `strings_respaldo.xml`).

## Commands

Run from the repo root with the Gradle wrapper:

```bash
./gradlew assembleDebug                 # build debug APK
./gradlew installDebug                  # build and install on connected device/emulator
./gradlew assembleRelease               # release build (R8 optimization enabled)
./gradlew lint                          # Android lint
./gradlew test                          # JVM unit tests (app/src/test)
./gradlew connectedAndroidTest          # instrumented tests (app/src/androidTest), needs device/emulator

# Single test class / method
./gradlew :app:testDebugUnitTest --tests "com.richi_mc.proyectodamn.ExampleUnitTest"
./gradlew :app:testDebugUnitTest --tests "com.richi_mc.proyectodamn.ExampleUnitTest.addition_isCorrect"
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.richi_mc.proyectodamn.ExampleInstrumentedTest
```

## Build setup (non-obvious bits)

- **AGP 9.x with built-in Kotlin**: there is no `org.jetbrains.kotlin.android` plugin applied — AGP 9 compiles Kotlin itself. Don't add the Kotlin plugin; add Kotlin-related libraries directly.
- **Gradle 9.6**, daemon JVM toolchain 25 (auto-provisioned via foojay, see `gradle/gradle-daemon-jvm.properties`). Configuration cache is on (`gradle.properties`), so build logic must be configuration-cache compatible.
- **SDK**: `compileSdk`/`targetSdk` 37, `minSdk` 29. Java source/target 11.
- **Dependencies** are declared in the version catalog `gradle/libs.versions.toml` and referenced as `libs.*`; add new ones there rather than hardcoding coordinates. Repositories are centralized in `settings.gradle.kts` (`FAIL_ON_PROJECT_REPOS`), so don't declare repositories in module build files.
- **R8 / shrinking**: release uses the new `optimization { }` DSL instead of `minifyEnabled`/`proguardFiles`. Keep rules live in `app/src/main/keepRules/*.keep` (AGP merges every file in that directory) — there is no `proguard-rules.pro`.

## UI stack

Classic Android Views (XML layouts + ViewBinding), not Jetpack Compose. Single Activity + Fragments with the Navigation component:

- `MainActivity` hosts a `DrawerLayout` (hamburger menu, `res/menu/menu_drawer.xml`), a `MaterialToolbar`, the `NavHostFragment` (`res/navigation/nav_graph.xml`) and a `BottomNavigationView` (`res/menu/menu_bottom_nav.xml`). **Menu item ids must equal nav-graph destination ids** — that is how `setupWithNavController` routes clicks. The only non-destination item is `R.id.salir`, handled manually with `finish()`.
- Each screen is a fragment under `ui/<pantalla>/` using `Fragment(R.layout.x)` + `XBinding.bind(view)` in `onViewCreated` (no binding fields). Adapters live in `ui/adapters/`; date/time formatting (es-MX) and the status chip helper `TextView.mostrarEstatus()` live in `ui/Formato.kt`.
- Theme: `Theme.ProyectoDAMN` → `Theme.Material3.DayNight.NoActionBar` with a custom M3 palette. All colors are in `values/colors.xml` with dark-mode values in `values-night/colors.xml` (there is no night theme file; the theme references color resources). Shared view styles (`Organizador.*`) are in `values/styles.xml`; category/status/month lists are in `values/arrays.xml`.
- Edge-to-edge: `AppBarLayout` takes the top inset via `fitsSystemWindows`; `MainActivity` pads the content `LinearLayout` (`R.id.contenido`) with the bottom system-bar/IME inset, so fragments don't handle insets themselves.
