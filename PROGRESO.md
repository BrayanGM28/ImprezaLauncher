# PROGRESO — ImprezaLauncher
Última actualización: 2026-12-27 · v0.5.2 (`versionCode 10`, `build-15`)

## Estado general
Hitos base (M0–M9) completados y en validación continua sobre el radio real TS10 K706 (`2000×1200 px`, Android 10 API 29):
- **v0.5.1 (`build-14`):** secuencia de arranque, retry autoplay y `MULTIPLE_TASK`.
- **v0.5.2 (`build-15`):**
  - Auto-play **100 % en segundo plano (headless)** mediante `MediaBrowser` (`MediaBrowserService`), `MediaSessionManager`, broadcast de widget y `KEYCODE_MEDIA_PLAY` sin abrir la ventana de YouTube Music encima del launcher al encender el carro.
  - Eliminado el botón de maximizar Maps del panel OBD y tarjetas de ventana; lanzar **Maps desde el cajón de Apps** lo abre a pantalla completa (`openPackageFullscreen`), mientras Base y Multimedia lo mantienen en sus recuadros (relanzando limpiamente con `-S` en ADB y `FLAG_ACTIVITY_CLEAR_TASK` en LaunchBounds).
  - Elevación automática del launcher (`REORDER_TASKS` + `CATEGORY_HOME` con supresión de auto-restaurado) al abrir **Apps**, **Ajustes del launcher**, **Accesos** o **Conexiones** para que Google Maps flotante no quede encima de los menús.

## Hitos
- [x] M0 Proyecto Gradle, tema/tokens, fuentes (respaldo sans-serif), manifest HOME, `PROGRESO.md`, paquete confirmado `com.bguerrero.imprezalauncher` (estado: hecho en código — pendiente compilar en CI)
- [x] M1 UI estática de Base (páginas 1 y 2), columna metálica, paneles de vidrio, carro procesado (`car_impreza.png`), diales 270°, reproductor y vista previa Noche/Día (estado: hecho en código — pendiente compilar en CI y validar en TS10)
- [x] M2 Ajustes: DataStore, menú completo de 13 secciones, saludo y fecha actualizados cada minuto, día/noche automático (horario y amanecer/atardecer NOAA), Pico y placa local y asistente inicial omitible (estado: hecho en código — pendiente compilar en CI y validar en TS10)
- [x] M3 Medios: `MediaListenerService` (`NotificationListenerService`), `MediaRepository` (`MediaSessionManager`, selección inteligente de sesión, carátula cacheada con `generationId`, interpolación local de progreso, seek, acciones personalizadas de YT Music, Radio FM con extracción de frecuencia por notificación y lanzamiento de fuentes) conectado al reproductor y al botón Radio (estado: hecho en código — pendiente compilar en CI y validar en TS10)
- [x] M4 OBD: interfaz, demo, integración ELM327 clásico/BLE, selector de variables, alertas con histéresis y atenuado (estado: hecho en código — pendiente validar en TS10)
- [x] M5 Ventanas: cliente ADB local (`dadb`), Laboratorio de ventanas, modos Base/Multimedia/Mapa (estado: hecho en código — pendiente validar en TS10)
- [x] M6 Conexiones y Zlink: mini panel, interruptores Wi-Fi/BT, estrategias reversibles de Zlink desactivadas por defecto (estado: hecho en código — pendiente validar en TS10)
- [x] M7 Mantenimiento: Room (`MaintenanceDatabase`), `MaintenanceRepository` (odómetro total/Trip A/Trip B OBD+GPS, registros con presión de 4 llantas, recordatorios, SOAT/Tecnomecánica), chips en encabezado y aro en botón Inicio (estado: hecho en código — pendiente validar en TS10)
- [x] M8 Cajón de apps, editor de accesos y políticas de ventana por app: `AppCatalogRepository` (mantiene launchers de fábrica visibles en el cajón, oculta solo este launcher, caché 96 px), `AppDrawerOverlay`, `ShortcutPickerOverlay`, íconos reales en página 2, apps ocultas y política Ventana/Pantalla completa por app (estado: hecho en código — pendiente validar en TS10)
- [x] M9 Rendimiento, robustez, respaldo/exportar, QA final y guía de instalación: `LauncherForegroundService` (`connectedDevice` + pausa con `SCREEN_OFF`), `BootReceiver`, `RollingLogger` (≤ 2 MB + copiar/limpiar en Diagnóstico), `BackupManager` JSON en Descargas, reglas R8, 4 suites de pruebas unitarias JUnit (`PicoYPlacaTest`, `DayNightScheduleTest`, `MaintenanceAlertsTest`, `ObdCatalogTest`), workflow CI actualizado (`testDebugUnitTest assembleDebug`) y `GUIA_INSTALACION.md` (estado: hecho en código — listo para GitHub Actions)

## Árbol de archivos (estado: completo / parcial / pendiente)
- `build.gradle`, `settings.gradle`, `gradle.properties`, `.gitignore` — completo
- `.github/workflows/android.yml` — completo — ejecuta `gradle testDebugUnitTest assembleDebug --stacktrace` y sube `ImprezaLauncher-debug`
- `app/build.gradle`, `app/proguard-rules.pro` — completo — `com.bguerrero.imprezalauncher`, Compose, DataStore, Room+KSP, Dadb, JUnit 4 y reglas R8
- `app/src/main/AndroidManifest.xml` — completo — permisos Android 10, `MAIN`+`HOME`+`DEFAULT`+`LAUNCHER`, `MediaListenerService`, `LauncherForegroundService` (`connectedDevice`), `BootReceiver`
- `app/src/main/res/drawable-nodpi/car_impreza.png`, `values/{colors,strings,styles}.xml` — completo
- `app/src/main/java/com/bguerrero/imprezalauncher/`:
  - `ImprezaApp.kt`, `MainActivity.kt` — completo
  - `adb/LocalAdbClient.kt` — completo (pendiente validar en TS10)
  - `apps/AppCatalogRepository.kt` — completo (mantiene launchers de fábrica accesibles en el cajón)
  - `connectivity/ConnectivityRepository.kt` — completo (pendiente validar en TS10)
  - `core/{LauncherState,DayNightSchedule,PicoYPlaca,RollingLogger}.kt` — completo
  - `data/{LauncherPreferences,BackupManager}.kt` — completo
  - `maintenance/{MaintenanceDatabase,MaintenanceRepository}.kt` — completo
  - `media/{MediaListenerService,MediaRepository}.kt` — completo
  - `obd/{ObdDataSource,ObdTransport,ClassicTransport,BleTransport,DemoTransport,Elm327,ObdCatalog,ObdRepository}.kt` — completo
  - `system/{LauncherForegroundService,BootReceiver}.kt` — completo
  - `ui/theme/{Tokens,Theme}.kt`, `ui/icons/LauncherIcons.kt` — completo
  - `ui/components/{StarfieldBackground,GlassPanel,LeftRail,GaugeDial,CarStatusView,MediaPlayerPanel,TopVehiclePanel,GaugePickerOverlay,M6Dialogs,AppDrawerOverlay}.kt` — completo
  - `ui/screens/{MainLauncherScreen,SettingsScreen,OnboardingOverlay}.kt` — completo
  - `windows/WindowController.kt` — completo (pendiente validar en TS10)
- `app/src/test/java/com/bguerrero/imprezalauncher/` — completo — `core/{PicoYPlacaTest,DayNightScheduleTest}.kt`, `maintenance/MaintenanceAlertsTest.kt`, `obd/ObdCatalogTest.kt`
- `GUIA_INSTALACION.md` — completo — pasos para GitHub, `adb install` y calibración en TS10
- `PROGRESO.md` — completo — este registro

## Decisiones tomadas (con motivo)
- **Launchers de fábrica visibles en cajón (M8/M9):** por instrucción de Brayan, `ImprezaLauncher` queda como `HOME` principal pero los launchers de fábrica (`com.android.launcher.*`) permanecen visibles en el cajón de **Apps** para poder cambiar/abrirlos cuando se requiera.
- **Servicio en primer plano + `SCREEN_OFF`:** `LauncherForegroundService` (`connectedDevice`) mantiene el proceso estable y pausa OBD/medios al apagar la pantalla.
- **Respaldo JSON en Descargas:** `BackupManager` exporta/importa un único JSON con `LauncherSettings` + odómetros + eventos + recordatorios + documentos en `Environment.DIRECTORY_DOWNLOADS`.

## Suposiciones por validar en el radio (cuando instales el APK de GitHub Actions)
- `targetSdk 28` con `minSdk 29`: compilación en CI e instalación en el TS10.
- Frecuencia de Radio FM (`com.android.fmradio.ext`) vía `NotificationListenerService`.
- Puerto ADB local (`5555` o `9876`), Dadb 1.2.9, `am task resize` y calibración de bordes freeform.
- Estrategia más efectiva para evitar inicio automático de Zlink al conectar Bluetooth.
- Precisión del respaldo GPS para odómetro y lanzamiento de apps con `LaunchBounds`.

## Resultados de pruebas en el radio (pegados por Brayan)
- **Prueba 1 (build-5, 2026-12-23):**
  - En el TS10 instaló con el ícono genérico de Android (`ImprezaLaunc..`), pero al abrirlo no inició.
  - En el celular (Android moderno), Google Play Protect bloqueó la instalación (`"App blocked to protect your device — This app can request access to sensitive data"`).
- **Correcciones aplicadas (v0.2.0):**
  1. Ampliado `abiFilters` a `'arm64-v8a', 'armeabi-v7a', 'x86_64'` (evita `UnsatisfiedLinkError` en `libandroidx.graphics.path.so` / `libdatastore_shared_counter.so` si el userland es de 32 bits).
  2. Subido `targetSdk` a `29` (Android 10 nativo, `requestLegacyExternalStorage="true"` y fallback a ADB local en interruptores Wi-Fi/BT), reemplazado `QUERY_ALL_PACKAGES` por `<queries>`, acotado almacenamiento a `maxSdkVersion="29"` y creado ícono adaptativo propio (`ic_launcher`).
  3. Evitado el lanzamiento automático de Google Maps al primer arranque en `MainLauncherScreen`, movido `LauncherForegroundService.start` a `onStart()` con `try/catch`, agregado `keyDirectory.mkdirs()` en `LocalAdbClient` y añadido `CrashReportActivity` para mostrar en pantalla cualquier excepción fatal si ocurriera.
- **Prueba 2 (build-6 / v0.2.0, 2026-12-23):**
  - `CrashReportActivity` funcionó en el TS10 y capturó el error exacto: `PatternSyntaxException` en `LocalAdbClient.kt:162` por llave de cierre sin escapar `}` en `Task\{[^}]*#(\d+)[^}]*}` (motor regex ICU de Android).
- **Corrección aplicada (v0.2.1):**
  - Escapadas todas las llaves en `LocalAdbClient.taskBlockRegex` (`Task\{[^\}]*#(\d+)[^\}]*\}`) y agregada prueba unitaria en `LocalAdbParserTest.kt`. Verificados todos los demás `Regex` del proyecto.
- **Prueba 3 en carro real (build-7 / v0.2.1, 2026-12-23):**
  - El launcher abrió en el TS10, mostró el Impreza, diales OBD2 en vivo, carátula y controles de YouTube Music / Radio FM y el mini panel de Conexiones.
  - Hallazgos reportados por Brayan y corregidos en **v0.3.0**:
    1. Botón **Ajustes** de la columna ahora abre Ajustes del sistema (y al mantener presionado: Ajustes del carro QF, Canbus, Android, Desarrollador); Ajustes del launcher sigue en página 2 arriba a la derecha.
    2. Ventanas/Modos: `Modo` ahora abre el selector con **Base**, **Multimedia + Maps**, **Solo Maps** y **Solo Multimedia**; eliminado el bucle en `ON_RESUME` que re-lanzaba YouTube Music/Maps a pantalla completa al volver con Home; ADB local ahora inicia con `--windowingMode 5` y prueba puertos `5555`/`9876` automáticamente; tocar el marco de Maps abre/ubica Maps.
    3. **OBD2**: ya no cierra el socket Bluetooth en `onPause()` al cambiar de pantalla (mantiene la conexión viva y solo pausa en `SCREEN_OFF`); lee todos los diales visibles en el ciclo 0; añadidos `timing`, `pedal`, `baro`, `abs_load`, `fuel_rate` y `economy`; el selector de diales funciona conectado o desconectado.
    4. **Personalización del fondo**: agregados controles para cantidad de estrellas (200–3000), tamaño de estrellas (0.6×–2.0×), intensidad de nebulosa (0–150 %), oscuridad hasta 20 % y opacidad de paneles de vidrio (45–90 %).
    5. **Conexiones**: toque largo en la columna o sobre Wi-Fi/Bluetooth abre directamente `ACTION_WIFI_SETTINGS` / `ACTION_BLUETOOTH_SETTINGS`.
    6. **Reproductor**: carátula más grande a la izquierda, título/artista corridos y botón **Fuente** movido al lado derecho debajo de **Expandir**.
    7. **Cajón de Apps**: íconos ampliados (`74 dp` / `66 dp` en celdas de `132 dp`).
- **Prueba 4 en carro real (build-8 / v0.3.0, 2026-12-24):**
  - ADB local autorizó en `127.0.0.1:5555`, pero `parseTasks()` no encontraba tareas (`"tarea no encontrada"`), dejando Maps con tamaño fijo por defecto (`(184,134)-(1350,847)`) y Multimedia a pantalla completa. Además, cada build firmaba con un `debug.keystore` distinto impidiendo actualizar encima.
  - Correcciones aplicadas en **v0.4.0 (`build-9`)**:
    1. **Ventanas y detección Android 10**: `LocalAdbClient` ahora consulta `am stack list` + `dumpsys activity activities` (soporta `TaskRecord{...}` y `taskId=`) con reintentos tras `--windowingMode 5`; `MainLauncherScreen` mide las coordenadas reales de pantalla (`WindowSlot` tras `com.qf.navigationbar` y `LeftRail`) para posicionar exactamente **Base** y **Multimedia + Maps**. Eliminados los modos `Solo Maps` y `Solo Multimedia`.
    2. **Barra lateral izquierda**: quitado `Inicio` (duplicado de la barra superior del TS10); **Modo** (`Base` ↔ `Multim.`) arriba con badge de alertas, **Wi-Fi** y **Bluetooth** separados con su propio icono y toque largo a redes/dispositivos del sistema.
    3. **Tema Subaru MFD**: agregado preset `SUBARU_MFD` (día y noche inspirados en la pantalla MFD del Impreza 2014) en **Apariencia**, conservando el tema Starlink clásico.
    4. **OBD2 (modelo OBDPulse v1.2)**: reemplazada la curva por puntos con solo 4 valores (`Potencia máx. @ RPM`, `Torque máx. @ RPM`) + añadida métrica `est_torque_nm` y PIDs nativos `0x62`/`0x63`.
    5. **Radio FM TS10**: ampliada lectura mediante `RemoteViews`, extras completos de notificaciones, receptores broadcast QF/TS10/AOSP y respaldo `Settings.System`.
    6. **Ajustes, carátula y Mantenimiento**: Ajustes ya no transparenta la pantalla Base debajo; carátula más grande ajustando espaciado de la barra; Mantenimiento rediseñado en 3 pestañas permitiendo editar intervalo (km/meses/días), fecha y kilometraje.
    7. **Actualizaciones sin perder datos y diagnóstico `.log`**: keystore persistente configurado en GitHub Secrets (`ANDROID_KEYSTORE_*`) para actualizar futuros APKs encima; respaldo automático en `Downloads/ImprezaLauncher_autobackup.json` con restauración en primer arranque; botón **Exportar archivo .log a Descargas** en Diagnóstico.
- **Prueba 5 en carro real (build-9 / v0.4.0, 2026-12-24):**
  - El nuevo sistema `.log` capturó con exactitud dos bugs clave en TS10 K706:
    1. En TS10 (`9876`) las 8 tareas sí se detectaron, pero `am task resize` falló con `NumberFormatException` en `ActivityManagerShellCommand.getBounds` porque Android 10 en esta firmware espera **espacios** (`am task resize <id> L T R B`), no comas (`L,T,R,B`). Además `withDevice` capturaba excepciones del shell y reintentaba en `5555` (`ECONNREFUSED`), ocultando el error real.
    2. Abrir el teclado virtual encogió toda la raíz (`LeftRail` + `SettingsScreen`) porque `Modifier.safeDrawingPadding()` incluía `WindowInsets.ime`.
  - Correcciones aplicadas en **v0.4.1 (`build-10`)**:
    1. **`am task resize` con espacios y puerto `9876` por defecto**: `LocalAdbClient` usa `am task resize $taskId L T R B` con respaldo `am task resizeable` + `am stack move-task`; separa conexión ADB de ejecución shell para no caer falsamente a `5555`; `adbLocalPort = 9876` por defecto.
    2. **Sin aplastamiento por teclado**: cambiado `.safeDrawingPadding()` a `.systemBarsPadding()` en `MainLauncherScreen.kt`.
    3. **Ajustes de pantalla (`CarSettings`) y música completa**: botón **Ajustes** abre primero `com.qf.carsettings` / ajustes de pantalla antes del menú Android; botón de abrir/expandir música en el reproductor abre la app activa a pantalla completa (`openActiveSourceApp`) y el toque largo abre **Multimedia + Maps**.
    4. **Diagnóstico FM**: escaneo de claves `radio`/`fm` en `Settings.System` y `Settings.Global` registrado en `.log`.

## Próximo paso exacto (UNA acción concreta)
Compilar `v0.4.1` en GitHub Actions y validar `build-10` (ventanas Base/Multimedia, teclado, Ajustes de pantalla y música completa) en el TS10.
