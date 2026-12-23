# PROMPT MAESTRO — Launcher Android para radio TS10 (Subaru Impreza G4 2014)

DIRECCION DE CARPETA DE TRABAJO Y ARCHIVOS: D:\Documents\Programas\Desarrollos\LauncherCarro

> **NOTA PARA BRAYAN (borrar esta nota al pegar):**
> 1. Pega este documento completo en un chat nuevo.
> 2. Adjunta en ese primer mensaje: (a) `pngwing_com.png` (el Impreza negro con fondo transparente), (b) `launcher_modo_base.png` (ilustración de referencia del modo Base) y (c) cuando puedas, el código de OBDPulse (zip o archivos de `obd/` y `bt/`).
> 3. Si el chat se queda sin espacio: abre otro, pega **este documento + el último `PROGRESO.md` + el zip del proyecto** (o los archivos marcados como "parcial"). La sección 17 explica el protocolo.
> 4. Lo que dice **ILUSTRACIÓN DE REFERENCIA** es el diseño visual; en caso de contradicción con este texto, **manda este texto** (incluye cambios posteriores a la imagen).

---

## 1. Rol, objetivo y reglas de trabajo

**Rol:** eres un ingeniero Android senior (Kotlin) y diseñador de interfaces para pantallas de carro. Vas a construir, de principio a fin, un **launcher Android personalizado** para el radio de mi carro.

**Objetivo:** una app launcher **rápida, eficiente y estable** que sustituya al launcher de fábrica del radio y reúna en una sola pantalla: mapas (Google Maps), reproductor multimedia, vehículo con datos OBD2 en vivo, accesos directos, conexiones, mantenimiento del carro y ajustes propios.

**Reglas de trabajo (obligatorias):**
1. Idioma: conversa conmigo en **español**. Interfaz de la app en español (es-CO) usando `strings.xml`. Identificadores de código en inglés. Comentarios breves en español.
2. **No inventes** APIs, comandos ni resultados. Todo lo marcado **POR VALIDAR** debe implementarse detrás de una interfaz o "estrategia" intercambiable, con plan B, y registrarse en `PROGRESO.md` para probarlo en el radio.
3. Si no puedes compilar o ejecutar nada en este chat, **dilo claramente**; escribe el código con cuidado, di qué supuestos hiciste y no afirmes que "compila" sin haberlo comprobado.
4. Entrega **archivos completos** con su ruta (no diffs sueltos), salvo cambios pequeños y explícitos.
5. Trabaja por **hitos pequeños** (sección 16) y mantén el **registro de avance** (sección 17) al día. No cambies decisiones ya tomadas sin preguntarme.
6. Calidad: sin dependencias pesadas, sin animaciones largas, sin trabajo innecesario en el hilo principal. Rendimiento primero (sección 14).
7. Seguridad: nada de root, no tocar particiones del sistema, no modificar el firmware. Cualquier acción que cambie el sistema (permisos, deshabilitar apps) debe ser **reversible**, estar **desactivada por defecto** y pedir confirmación.

---

## 2. Resumen del producto

Launcher horizontal, inspirado en la distribución de Android Auto, con estética Subaru (azul noche, vidrio, metal). Tiene **tres modos de pantalla**: **Base** (mapa + panel del vehículo/accesos + reproductor), **Multimedia** (app multimedia grande + mapa angosto) y **Mapa** (mapa casi a pantalla completa). Una **columna izquierda siempre visible** con los botones principales. Todo lo configurable se controla desde un menú de **Ajustes del launcher** a pantalla completa (sin ocultar la columna).

Nombre de trabajo: **ImprezaLauncher** · applicationId sugerido: `com.nguevara.imprezalauncher` (confírmalo conmigo en el hito M0).

---

## 3. Entorno de ejecución (datos reales verificados por ADB)

| Dato | Valor |
|---|---|
| Radio | TS10, placa K706 / ROCO (MG19), producto K706, marca ROCO |
| SoC / memoria | Unisoc UIS7862S (`ums7862s_1h10`), 8 núcleos, 8 GB RAM, 128 GB ROM |
| **Android real** | **10 (API 29)**. La pantalla "Acerca de" muestra "16", pero `ro.build.version.sdk = 29` |
| ABI | 64 bits (arm64-v8a); Zlink es 32 bits (armeabi-v7a) |
| Pantalla | QLED 9", **2000 × 1200 px**, **320 dpi (density 2.0)** → 1000 × 600 dp, horizontal fijo |
| Features | Bluetooth y BLE, Wi-Fi, Wi-Fi Direct, `freeform_window_management`, `picture_in_picture`, `activities_on_secondary_displays` |
| Ajustes globales | `enable_freeform_support = 1`, `force_resizable_activities = 1` |
| Servicios Google | Google Play y Play Services instalados; Maps, Waze, YouTube, YouTube Music, Chrome instalados. **Spotify no está instalado** (instalable). |
| Botones | **Sin botón físico de inicio.** El sistema tiene gestos de varios dedos que funcionan bien: **no los interceptes** |
| Barra del sistema | Hay `com.qf.navigationbar` (barra de fábrica). El sistema reporta `h535dp` de alto de configuración. **POR VALIDAR** el área realmente disponible: calcula el layout con las medidas reales de la ventana (`WindowInsets`/mediciones), no con números fijos |
| Launcher actual | Pila "home" = `com.android.launcher.undercurrent` (familia QF_Launcher). No hay launcher predeterminado fijado (aparece el selector) |
| Depuración | ADB por red habilitado en el radio. `service.adb.tcp.port` = 5555; yo me conecté con éxito a `192.168.0.116:9876`. **POR VALIDAR** cuál puerto escucha en el propio radio (probar 5555 y 9876; el puerto debe ser configurable) |
| Ventanas | Maps hoy flota en una **pila freeform** con límites (184,134)–(1350,847). Termux, Ajustes, Keep y CarSettings abren a pantalla completa |

**Aplicaciones del radio con sus componentes de lanzamiento (verificados):**

- Maps: `com.google.android.apps.maps/com.google.android.maps.MapsActivity`
- Waze: `com.waze/.FreeMapAppActivity`
- YouTube Music: `com.google.android.apps.youtube.music/.activities.MusicActivity`
- YouTube: `com.google.android.youtube/.app.honeycomb.Shell$HomeActivity`
- Radio FM (fábrica): `com.android.fmradio.ext/com.android.fmradio.FmMainActivity`
- Zlink (Android Auto / CarPlay): `com.zjinnova.zlink/com.zjinnova.android.zlink.features.main.MainActivity`
- OBDPulse (mi app): `com.nguevara.obdpulse/.MainActivity`
- Música de fábrica: `com.qf.musicplayer/.ui.MainActivity` · Video: `com.qf.videoplayer/.ui.VideoPlaybackMainActivity`
- Teléfono/Bluetooth de fábrica: `com.qf.bluetooth/.BluetoothActivity` (música BT: `.MusicActivity`)
- Ajustes del carro: `com.qf.carsettings/.activity.CarSettingsActivity`
- Sonido / DSP: `com.qf.soundeffect/.SoundActivity`
- Canbus / vehículo: `com.qf.vehicle/.activities.VehicleMainActivity`
- Cámara de reversa: `com.qf.backcar/.MainActivity` (la dispara el firmware: **tu launcher nunca debe bloquearla ni robarle el foco**)
- Ajustes de Android: `com.android.settings`
- Spotify (no instalado): `com.spotify.music`
- Xuper: paquete sin confirmar (posible `com.netxxus.vip`). Debe ser configurable por paquete.

Las apps "launcher de fábrica" tipo `com.android.launcher.*` (temas `EmptyThemeActivity`/`CustomThemeActivity`) deben **ocultarse** del cajón de apps.

**Sesiones de medios observadas (`dumpsys media_session`):**
- **YouTube Music:** sesión "YouTube playerlib" con metadatos (título, artista, carátula), progreso, **seek soportado**, acciones personalizadas (aleatorio, repetición) y `launchIntent`.
- **Radio FM:** sesión `FmRadioApp` (paquete `com.android.fmradio.ext`, uid 1000) activa, con play/pausa/stop/anterior/siguiente/adelantar, pero **sin metadatos y sin launchIntent**. Para mostrar la frecuencia habrá que probar otras vías (**POR VALIDAR**: leer la notificación de la app con `NotificationListenerService`, intents/broadcast de la app FM). Si no se logra, mostrar "Radio FM" con un icono.

**Zlink (hallazgos del `dumpsys package`):** app del sistema v6.1.06 (`/system/app/zlink5`, build "qianfeng"). Arranca un `DaemonService` al encender el radio (receptor `StartupBroadcastReceiver` con `LOCKED_BOOT_COMPLETED` y acciones propias). Tiene concedidos `SYSTEM_ALERT_WINDOW` y permisos privilegiados de Bluetooth/red. **No declara un receptor de conexión Bluetooth en el manifiesto**, así que el arranque de Android Auto al conectar mi celular se decide dentro de su servicio. También está instalado `com.google.android.projection.gearhead`.

---

## 4. Vehículo y OBD2

- **Carro:** Subaru Impreza G4 2.0i Sedan 2014, negro (motor FB20 boxer 2.0 L; como referencia aproximada 148 hp a 6200 rpm — **verificar**). Transmisión: preguntar en la configuración (manual / CVT).
- **Adaptador:** ELM327 por Bluetooth (clásico SPP o BLE). Mi app **OBDPulse** (`com.nguevara.obdpulse`, repo `https://github.com/BrayanGM28/OBD2-APP`) ya lo soporta: según su README es Kotlin + Jetpack Compose, ELM327 clásico y BLE, con capas separadas (`bt/` transporte, `obd/Elm327.kt` sesión), recuerda el último adaptador y tiene modo demo.
- **Pendiente:** voy a pasarte el código de OBDPulse para que reutilices sus protocolos, PIDs, odómetro y variables propias de Subaru. Hasta entonces implementa una capa OBD propia con la interfaz de la sección 11 y un **modo demo** completo.
- **PIDs estándar a soportar (si el carro los reporta):** 0x04 carga del motor, 0x05 refrigerante, 0x06/0x07 ajuste de combustible corto/largo, 0x0A presión de combustible, 0x0B presión del múltiple, 0x0C RPM, 0x0D velocidad, 0x0F aire de admisión, 0x10 MAF, 0x11 acelerador, 0x2F nivel de combustible, 0x42 voltaje del módulo, 0x46 temperatura ambiente, 0x5C temperatura de aceite (si existe), más `ATRV` (voltaje de batería). Descubrir los soportados con 0100/0120/0140/0160.
- **No existe PID estándar de potencia ni de odómetro** (ver secciones 11 y 13).

---

## 5. Pantalla, geometría y modos

Referencia: **2000 × 1200 px = 1000 × 600 dp** (1 dp = 2 px). Implementa con medidas **proporcionales/medidas reales** y usa estos valores como referencia. Márgenes y separaciones: **24 px (12 dp)**.

### Modo BASE
```
┌──────┬──────────────────────────┬──────────────────────┐
│ RAIL │                          │ PANEL VEHÍCULO       │
│ 140  │  VENTANA MAPS            │ (página 1) o         │
│ px   │  1000 × 1152 px          │ ACCESOS (página 2)   │
│      │                          │ 764 × 612 px         │
│      │                          ├──────────────────────┤
│      │                          │ REPRODUCTOR          │
│      │                          │ 764 × 516 px         │
└──────┴──────────────────────────┴──────────────────────┘
```
- Rail: x 24–164, y 24–1176. Mapa: x 188–1188, y 24–1176. Panel superior: x 1212–1976, y 24–636. Reproductor: x 1212–1976, y 660–1176.

### Modo MULTIMEDIA
- Rail igual. **Ventana de la app multimedia** (YouTube, Spotify, Radio, Navegador u otra, con video en vivo): x 188–1384, y 24–1176. **Maps** angosto a la derecha: x 1408–1976, y 24–1176.

### Modo MAPA
- Rail igual. **Maps**: x 188–1976, y 24–1176.

Las ventanas de Maps y de la app multimedia **son ventanas reales de otras apps** (no se pueden incrustar). El launcher dibuja detrás un marco/fondo de vidrio y las posiciona (sección 9). Sus esquinas serán rectas: usa radios pequeños en los marcos para que no se note.

---

## 6. Sistema de diseño

**Estética:** Subaru Starlink moderno: azul marino profundo con estrellas sutiles, paneles de vidrio, botones metálicos, íconos limpios. Nada de marcos blancos brillantes. **No uses logos ni marcas de Subaru/Starlink** (solo inspiración).

### Colores (tokens)
| Token | Noche | Día |
|---|---|---|
| `bg_top` / `bg_bottom` | `#04091A` → `#0A1730` | `#0B1D3A` → `#16335F` |
| `nebula` | `#1C408C` al 45 % (manchas difusas, precalculadas) | `#2A5CB0` al 25 % |
| `stars` | visibles (≈900 puntos, tamaños 0.6–1.8 px) | muy tenues o apagadas |
| `glass_fill` | `#09142A` al **72 %** | `#10284A` al **70 %** |
| `glass_border` | blanco al 10 % (1 px), solo en paneles derechos y mapa; **sin borde** en la columna | igual |
| `text` | `#EAF1FB` | `#F2F6FC` |
| `text_muted` | `#8B9DBA` | `#A5B6D1` |
| `text_soft` | `#BECBE0` | `#C9D6EA` |
| `accent` | `#4AA3FF` | `#5BB0FF` |
| `warn` | `#FFB020` | igual |
| `crit` | `#FF5252` | igual |
| `ok` | `#40CB7A` | igual |
| `gauge_track` | `#263652` | `#2A4068` |

El **modo día también es azul oscuro** (nunca blanco). El modo día/noche del propio Google Maps es independiente (se configura en Maps; recomendar "automático").

### Tipografía
**Inter** (Regular 400, Medium 500, SemiBold 600, Bold 700). Incluir los TTF en `res/font` (licencia OFL); si faltan, usar `sans-serif` del sistema. Números con cifras tabulares (`tnum`) en diales y cronómetros.

| Uso | px | sp |
|---|---|---|
| Etiquetas de la columna | 22 | 11 |
| Saludo | 38 SemiBold | 19 |
| Fecha | 30 Medium | 15 |
| Valor del dial | 38 Bold | 19 |
| Unidad / etiqueta de dial | 20 / 22 | 10 / 11 |
| Título de canción | 36 Bold | 18 |
| Artista | 28 | 14 |
| Tiempos de reproducción | 22 | 11 |
| Texto de ajustes (lista) | 32 | 16 |

### Formas y tamaños
- Paneles de vidrio: radio **30 px (15 dp)**. Mosaicos de la columna: radio 26 px.
- **Áreas táctiles ≥ 56 dp; recomendado 64 dp** (es un carro en movimiento).
- Barra de progreso del reproductor: pista de 12 px, perilla de 32 px, **área táctil de 56 dp**.

### Botones metalizados (columna izquierda)
- Cuerpo: degradado vertical `#5A6678` (arriba) → `#3A4556` → `#232B38` (abajo); resaltado interior superior de 1 px `#8FA0B8` al 50 %; **sin contorno blanco**; sombra suave inferior.
- Íconos monocromos claros `#E6EEF8`. El color solo comunica estado: punto verde (conectado), aro ámbar/rojo (alerta), halo azul (activo).
- Presionado: oscurece 12 % y baja 1 dp.
- El marco que agrupa los botones: fondo de vidrio sin borde.

### Efectos (baratos)
- Fondo (estrellas + nebulosa): **un bitmap pregenerado** una sola vez y cacheado. Sin desenfoque en tiempo real.
- Carro: resplandor azul suave **reducido** (opacidad ≈ 0.35, radio pequeño), foco radial tenue detrás y elipse de luz en el piso; todo precomponido en un bitmap.
- Animaciones: máximo 200 ms (cambio de página, estado de botones, valor de diales con interpolación corta). Nada decorativo continuo.

### Íconos
Vector propio (`ImageVector`/`VectorDrawable`): inicio, modo (rejilla 2 columnas), conexiones (Wi-Fi + Bluetooth), apps (3×3), Zlink (teléfono con triángulo), radio, ajustes (engranaje), fuente de música (nota + chevron), expandir, anterior/siguiente/play/pausa. Sin paquetes de íconos externos.

---

## 7. Componentes y comportamiento

### 7.1 Columna izquierda (siempre visible en los tres modos)
De arriba hacia abajo: **3 botones, Apps grande al centro, 3 botones** (distribución uniforme del espacio vertical). Mosaicos de 116 px de ancho (x 36–152); pequeños de ~120 px de alto, Apps de ~176 px.

| # | Botón | Toque | Mantener presionado |
|---|---|---|---|
| 1 | **Inicio** | Va a modo Base, página 1 | Va a modo Base, página 2 (accesos) |
| 2 | **Modo** (muestra el modo actual) | Cambia Base → Multimedia → Mapa → Base | Menú para elegir el modo |
| 3 | **Conexiones** (Wi-Fi + Bluetooth) | Mini panel con **dos interruptores** (Wi-Fi y Bluetooth) y los **nombres** de la red y del dispositivo conectados | Abre los ajustes del sistema (Wi-Fi/Bluetooth) |
| 4 | **Apps** (grande) | Abre el cajón de apps | — |
| 5 | **Zlink** | Abre Zlink | Menú: "Evitar inicio automático de Zlink/Android Auto" (sección 10) |
| 6 | **Radio** | Abre la radio FM de fábrica | Menú: Sonido/DSP, Bluetooth/teléfono de fábrica |
| 7 | **Ajustes** | Abre los ajustes de Android | Menú: Ajustes del carro (QF), Canbus, Opciones de desarrollador |

- **Insignia de alertas:** si hay una alerta OBD activa (o mantenimiento vencido) y **no** estás en Base página 1, el botón **Inicio** muestra un aro ámbar/rojo y su etiqueta cambia al valor en alerta (ej. "108 °C"). Tocarlo lleva al panel.
- Indicadores: punto verde en Conexiones cuando Wi-Fi o Bluetooth están conectados; etiqueta del botón Modo = "Base", "Multimedia" o "Mapa".
- El interruptor de Wi-Fi/Bluetooth: ver sección 10 (API pública o ADB local).

### 7.2 Panel superior derecho — Base, página 1 (vehículo)
Panel de vidrio 764 × 612 px con **deslizamiento horizontal** entre 2 páginas (puntos indicadores abajo, píldora activa de 32 px, punto inactivo de 10 px).
1. **Encabezado:** saludo según la hora: "Buenos días / Buenas tardes / Buenas noches, {nombre}" (nombre editable). A la derecha la **fecha** (sin hora): "Martes 22 dic" (es-CO). Debajo del saludo: punto verde + "OBD conectado" (o gris + "OBD desconectado").
2. **Aviso de pico y placa** (si aplica ese día): chip en el encabezado, ver 13.3. También chips de mantenimiento vencido (13.2).
3. **Carro:** imagen del Impreza negro (PNG que adjunto), centrado/derecha, ~520 px de ancho, con luz de borde reducida, foco y brillo del piso.
   - **Atenuado** (sin conexión OBD): opacidad 45 % y sin saturación.
   - **Alerta:** brillo ámbar/rojo **limitado a la silueta del carro** sobre la zona asociada, un punto/anillo ("pin") en esa zona, y una **píldora** a la izquierda con texto corto ("Temp. alta · 108 °C") unida al pin por una línea fina. Tocar la píldora la silencia hasta que cambie la severidad.
   - Zonas del carro (coordenadas relativas a la imagen recortada): capó (refrigerante, aceite, carga), parrilla/frente (aire de admisión), bajo el capó lateral (batería). Cada variable tiene una zona configurable.
4. **Cuatro diales** (fila bajo el carro, celdas de 177 px): arco de **270°** desde 135°, radio ~70 px, trazo 14 px, extremos redondeados, pista `gauge_track`; valor al centro (38 px Bold), unidad debajo, etiqueta bajo el dial. Color: `accent` normal, `warn` o `crit` según umbrales. Tocar un dial lo reemplaza por otra variable (selector); mantenerlo presionado abre sus umbrales.

### 7.3 Panel superior derecho — Base, página 2 (accesos)
- Mismo encabezado (saludo + fecha).
- **Cuadrícula de 3 × 2 con 6 accesos directos** a apps, con el **ícono propio de cada app** y su nombre. **Mantener presionado un acceso** abre el selector de apps para cambiarlo por otro.
- A la derecha (o en un mosaico alto de dos filas) un **mosaico con aspecto de app: "Ajustes del launcher"** que abre el menú de ajustes (sección 8) **a pantalla completa en el área de contenido, sin ocultar la columna izquierda**.

### 7.4 Reproductor (panel inferior derecho, Base)
Panel de vidrio 764 × 516 px. **Sin el nombre de la app y sin barra de fuentes.**
- **Arriba izquierda:** botón **Fuente** (ícono nota + chevron). Abre una hoja con las fuentes: **YouTube Music (por defecto al iniciar)**, YouTube, Spotify, Radio, Xuper, Música local (más cualquier app multimedia activa). Elegir una fuente la deja como activa; si no tiene sesión de medios, se lanza su app (en modo Multimedia) y se espera la sesión.
- **Arriba derecha:** botón **Expandir** → pasa a modo **Multimedia** con la app de la fuente activa en la ventana grande. **Doble toque sobre la carátula** hace lo mismo. Mantener presionado Expandir → abrir esa app a pantalla completa real (opcional en ajustes).
- **Centro:** carátula (~300–320 px, radio 28), título (1 línea con elipsis), artista.
- **Barra de progreso** grande y **funcional**: se arrastra para buscar posición (seek), con tiempos transcurrido/total; si la fuente no admite seek (radio) se muestra "En vivo" y se deshabilita.
- **Controles grandes:** anterior, **play/pausa (círculo de ~104 px)**, siguiente; área táctil ≥ 96 px. Más acciones personalizadas de la sesión (aleatorio/repetir) como íconos pequeños si existen.
- **Selección de sesión activa:** usa `MediaSessionManager.getActiveSessions` (requiere `NotificationListenerService`). Si hay varias, elige la que está reproduciendo; si ninguna, la última fuente usada.
- **Radio FM:** controles por su sesión (anterior/siguiente = emisora), título "Radio FM" y, si se logra, la frecuencia. **Música local:** usar `com.qf.musicplayer` si publica sesión (POR VALIDAR); si no, un reproductor propio sencillo (Media3/ExoPlayer + MediaStore) en un hito tardío.
- **Sin sesión ni app:** estado vacío con botón "Abrir YouTube Music".

### 7.5 Cajón de Apps
- Se abre dentro del área de contenido (la columna sigue visible). Cuadrícula de íconos grandes, orden alfabético, buscador.
- Excluye temas de launcher de fábrica y las apps que yo oculte.
- Toque: abre la app según su **política de ventana** (sección 9). Mantener: menú "Añadir a accesos", "Información de la app", "Ocultar".

---

## 8. Ajustes del launcher (menú a pantalla completa, columna visible)

Diseño: lista de secciones a la izquierda (≈ 520 px) y detalle a la derecha. Filas de ≥ 72 dp. Guardado inmediato. Secciones:

1. **General:** nombre del conductor, idioma (es-CO), unidades (°C/°F, km/mi, psi/bar/kPa), **modo del reproductor por defecto** (YouTube Music), mapa por defecto (Maps / Waze).
2. **Apariencia:** modo día/noche — *Automático por horario* (horas de inicio y fin), *Automático por amanecer/atardecer* (con ubicación), *Siempre día*, *Siempre noche*; intensidad de estrellas; brillo del fondo.
3. **Panel del vehículo:** elegir las **4 variables de los diales** (solo las que el carro soporte), orden, escala y decimales, **umbrales de advertencia/crítico**, zona del carro de cada variable, activar sonido de alerta (apagado por defecto).
4. **OBD2:** adaptador (lista de emparejados + buscar), tipo (clásico/BLE), conexión automática, intervalo de consulta, **modo demo**, perfil del carro (transmisión, curva de potencia estimada), "importar variables desde OBDPulse" (cuando tengamos su código).
5. **Accesos directos:** editar los 6 accesos de la página 2.
6. **Mantenimiento y registros:** ver sección 13.
7. **Odómetros:** total, Trip A, Trip B, calibración.
8. **Pico y placa:** ver 13.3.
9. **Conexiones y Zlink:** estrategias de Wi-Fi/Bluetooth, "Evitar inicio automático de Zlink/Android Auto", estado de la conexión ADB local.
10. **Ventanas:** estrategia de ventanas, laboratorio de ventanas, desfases de borde (px) para calibrar, política por app (ventana principal / pantalla completa), tamaños de cada modo.
11. **Música:** fuentes disponibles, paquete de Xuper, orden de fuentes.
12. **Respaldo:** exportar/importar toda la configuración y registros (JSON en Descargas).
13. **Diagnóstico y acerca de:** versión, registro de eventos (copiar), prueba de ADB local, estado de permisos, datos del dispositivo.

**Primer arranque (asistente, cada paso se puede omitir):** fijar el launcher predeterminado, permisos (ubicación, almacenamiento), acceso a notificaciones (para el reproductor), ignorar optimización de batería, autorizar ADB local, elegir adaptador OBD, nombre del conductor, modo día/noche, elegir accesos.

---

## 9. Gestión de ventanas (la parte más delicada)

Maps y las apps multimedia son ventanas ajenas. El radio ya tiene freeform activo. **Implementa una interfaz `WindowController` con estrategias intercambiables y un "Laboratorio de ventanas"** (en Diagnóstico) para probarlas en el radio y registrar el resultado.

**Estrategia A — ADB local (preferida, POR VALIDAR):** el launcher se conecta por socket a `adbd` del propio radio (`127.0.0.1`, puerto configurable 5555/9876) con una librería cliente de ADB (candidatas: `dadb`, `libadb-android`; verificar compatibilidad con API 29). La primera vez el radio muestra un aviso de autorización RSA ("Permitir siempre"); la clave se guarda en la app. Con permisos de shell se pueden ejecutar:
- `am start -n <componente> --windowingMode 5` (freeform) o iniciar normal y luego redimensionar.
- `am task resize <TASK_ID> L,T,R,B` (**los límites van en un solo argumento separados por comas**, en Android 10).
- Listar tareas/pilas: `am stack list` (POR VALIDAR en este firmware) o `dumpsys activity activities` filtrado, para obtener `TASK_ID`, estado y límites.
- Mover al frente, cerrar tareas, `appops`, `pm`, `settings`, `svc`, `cmd notification allow_listener` (para dar acceso a notificaciones al propio launcher).
- Un intento previo de `am task resize 410 188 24 1188 1176` (con espacios) falló y la conexión se cerró: **recordar la sintaxis con comas** y manejar caídas de conexión con reintentos.

**Estrategia B — API pública:** `ActivityOptions.setLaunchBounds(Rect)` al lanzar la app desde el launcher (con freeform habilitado, esto puede abrirla en ventana libre). POR VALIDAR. No permite redimensionar una tarea ya abierta (habría que relanzarla).

**Estrategia C — respaldo:** abrir la app a pantalla completa y ofrecer un botón de regreso (el launcher sigue accesible con el gesto/botón de inicio del sistema).

**Comportamiento esperado:**
- Pasar de Base a Multimedia/Mapa: reposicionar la tarea de Maps al rectángulo del modo y abrir/reposicionar la app multimedia; el regreso restaura los límites del modo.
- **Re-aplicar los límites** cada vez que el launcher vuelve a primer plano y tras lanzar una app. No consultar el estado en bucle: solo en eventos y con un máximo de 1 consulta por segundo mientras el launcher está visible.
- **Calibración de bordes:** los marcos/títulos de las ventanas freeform pueden añadir decoración; deja desfases configurables y comprueba si el firmware dibuja barra de título.
- Máximo **2 apps en ventana a la vez** (Maps + una multimedia) para cuidar la RAM.
- Política por app: ventana principal por defecto; pantalla completa para apps que se comporten mal (por ejemplo cámara o apps con orientación bloqueada).
- No interferir con la cámara de reversa ni con los gestos del sistema.

---

## 10. Conexiones y Zlink

**Wi-Fi y Bluetooth (mini panel de Conexiones):**
- Nombre de la red Wi-Fi (requiere permiso de ubicación y ubicación activa en Android 10) y nombres de dispositivos Bluetooth conectados (perfiles A2DP/HFP vía `BluetoothAdapter.getProfileProxy`).
- Interruptores: `targetSdk 28` permite `WifiManager.setWifiEnabled` y `BluetoothAdapter.enable/disable`; alternativa: ADB local (`svc wifi enable|disable`, `svc bluetooth enable|disable`). Decide en M0/M6 y deja la otra como respaldo. Enlace a los ajustes del sistema con mantener presionado.

**Zlink / Android Auto — el problema real:** cada vez que conecto el celular por Bluetooth, **se inicia Android Auto solo** y no puedo usar el launcher del carro sin desconectar. Quiero poder conectar el celular por Bluetooth o hotspot **sin** que arranque Zlink/AA. El botón Zlink (mantener presionado) debe ofrecer un interruptor "**Evitar inicio automático**". Implementa **estrategias enchufables, todas POR VALIDAR y reversibles, desactivadas por defecto:**
1. **Ajuste propio de Zlink** (si existe una opción de inicio automático en su pantalla de ajustes): abrir esa pantalla con un acceso directo.
2. **Permiso de superposición:** `appops set com.zjinnova.zlink SYSTEM_ALERT_WINDOW deny` (en Android 10 puede impedir que Zlink abra su actividad desde segundo plano). Restaurable con `allow`.
3. **Reacción del launcher:** escuchar la conexión Bluetooth del celular y, si el interruptor está activo, **traer el launcher al frente** y/o `am force-stop com.zjinnova.zlink` (sin deshabilitar el paquete).
4. **Nunca** `pm disable` por defecto (solo como opción avanzada con advertencia clara).
Registrar en `PROGRESO.md` cuál estrategia funcionó (depende de las pruebas con `logcat` que haré en el radio). Si el botón Zlink está en modo "evitar", el toque normal sigue abriendo Zlink manualmente.

---

## 11. Capa OBD2 (arquitectura)

- Interfaz `ObdDataSource` con `StateFlow<ObdSnapshot>` donde `ObdSnapshot` contiene: estado de conexión (`Desconectado/Conectando/Conectado/Error`), mapa de valores por variable, marca de tiempo, PIDs soportados.
- Implementaciones: `DemoObdSource` (valores simulados creíbles, con una alerta de prueba), `Elm327ClassicSource` (SPP, UUID `00001101-0000-1000-8000-00805F9B34FB`), `Elm327BleSource` (servicios típicos FFE0/FFF0, detección automática). Más adelante: integrar el código de OBDPulse.
- Inicialización ELM327: `ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATH0`, `ATSP0`; luego `0100/0120/0140/0160` para saber qué PIDs hay.
- **Consulta eficiente:** pedir solo las variables visibles (diales y alertas), turno rotatorio, ≈ 5–8 PIDs/s, pausar cuando la pantalla esté apagada o el motor apagado (RPM = 0 durante N segundos).
- **Conexión automática:** al detectar el adaptador guardado (eventos `ACL_CONNECTED` y reintentos con espera creciente), sin escaneos continuos (en Android 10 el escaneo exige ubicación; conectar por MAC guardada evita escanear).
- **Potencia estimada:** etiquetarla "estimada". Fórmula inicial: carga del motor (PID 0x04) × curva de potencia máxima aproximada del motor según RPM (curva editable en ajustes). Alternativa por MAF si hay datos.
- **Alertas:** estados `Normal/Advertencia/Crítico` con **histéresis** (≈ 2 unidades) para evitar parpadeo. Umbrales por defecto (todos editables): refrigerante 105 / 112 °C; voltaje fuera de 12.0–14.9 V con RPM > 500; carga > 90 %; aire de admisión > 60 °C; RPM 6200 / 6800; aceite 120 °C; combustible < 15 %.
- **Catálogo inicial de variables** (id, nombre corto, unidad, rango, decimales, zona del carro): refrigerante (°C, 40–130, capó), batería (V, 10–16, 1 dec), carga motor (%, 0–100), aire admisión (°C, 0–80), RPM, velocidad, acelerador, MAF (g/s), presión múltiple (kPa), ajustes de combustible (%), aceite (°C), combustible (%), potencia estimada (kW/hp). PIDs extendidos de Subaru (CVT, etc.): **pendientes de OBDPulse**.

---

## 12. Medios (arquitectura)

- `MediaListenerService` (un `NotificationListenerService`) que habilita `MediaSessionManager.getActiveSessions`.
- `MediaRepository` expone: fuente activa, metadatos, estado, posición (con interpolación local para la barra), acciones permitidas, `launchIntent`. Debe sobrevivir a la muerte de las sesiones.
- Abrir app de una fuente: usar su `launchIntent` si existe; si no, el componente de la sección 3.
- Carátula: decodificar y **cachear** en tamaño de pantalla; no mantener bitmaps enormes.

---

## 13. Mantenimiento, odómetros y pico y placa

### 13.1 Odómetros
- OBD2 estándar **no entrega odómetro** en este carro (POR VALIDAR con OBDPulse). Implementa un odómetro **calculado**: integrar velocidad (OBD o GPS como respaldo) mientras el motor está encendido, partiendo de un **valor inicial que yo ingreso** y que puedo recalibrar cuando quiera.
- **Total, Trip A y Trip B** (con reinicio), unidades configurables. Guardar cada ~30 s y al apagar. Todo con Room.

### 13.2 Registros y recordatorios
- Registro de eventos: **cambio de aceite y filtro, frenos, presión de llantas** (4 ruedas, manual), refrigerante, agua del limpiaparabrisas, plumillas, filtro de aire, rotación de llantas, líquido de frenos, batería, y eventos libres. Campos: fecha, kilometraje, notas, costo opcional.
- **Recordatorios por kilómetros y/o fecha** (todos editables; valores iniciales sugeridos: aceite 5000 km / 6 meses, refrigerante 6 meses, agua de limpiaparabrisas 1 mes, plumillas 12 meses, presión de llantas 15 días).
- **SOAT** y **revisión técnico-mecánica**: fecha de vencimiento y aviso con anticipación configurable (30/15/7 días).
- Salida: chips en el encabezado del panel (página 1), aro en el botón Inicio y lista en Ajustes.

### 13.3 Pico y placa
- Datos locales: **placa** (se guarda solo en el dispositivo), **mapa día → dígitos finales restringidos** (configurable por día, porque la regla cambia según ciudad y año), ciudad como etiqueta libre y franja horaria opcional.
- Aviso en el encabezado: "Hoy tienes pico y placa" cuando el último dígito de la placa coincide. No asumas reglas de ninguna ciudad.

---

## 14. Arquitectura técnica, permisos y rendimiento

**Stack:** Kotlin, Jetpack Compose (Material 3 solo si hace falta; tema propio), Coroutines/Flow, DataStore (preferencias), Room (registros), inyección **manual** (sin Hilt). Un solo módulo con paquetes: `ui`, `core`, `obd`, `media`, `windows`, `system` (conexiones), `maintenance`, `adb`, `data`. `compileSdk` estable reciente, **`minSdk 29`**, **`targetSdk 28` (recomendado, POR VALIDAR; si da problemas usar 29 y mover los interruptores a ADB local)**, ABI `arm64-v8a`. Minificación con R8 y **Baseline Profile** en release.

**Manifest del launcher:** actividad principal con `MAIN` + `HOME` + `DEFAULT` + `LAUNCHER`; `launchMode="singleTask"`; orientación horizontal fija; `resizeableActivity="true"`; `configChanges="orientation|screenSize|smallestScreenSize|screenLayout|density|uiMode|keyboard|keyboardHidden"` (no recrear); tema sin ActionBar y con fondo oscuro desde el arranque (sin destello blanco).

**Permisos esperados:** `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `INTERNET` (socket local ADB), `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `WRITE_EXTERNAL_STORAGE`/`READ_EXTERNAL_STORAGE` (respaldo, con `targetSdk 28`), `QUERY_ALL_PACKAGES` (inofensivo en API 29, útil si cambia el target), acceso a notificaciones (autorización del usuario). `SYSTEM_ALERT_WINDOW` solo si fuera imprescindible.

**Servicio:** un `Service` en primer plano (`foregroundServiceType="connectedDevice"`, notificación mínima) que mantiene OBD, ADB local y sesiones. Pedir ignorar optimización de batería y registrar autoarranque, porque el firmware cierra apps en segundo plano.

**Reglas de rendimiento (obligatorias):**
- `Application.onCreate` mínimo; todo lo demás perezoso. Arranque en frío objetivo: **primer frame útil en menos de 1.5 s**.
- Diales dibujados con `Canvas`/`drawArc`; actualizar la UI de OBD a **máximo 4 Hz** y solo si el valor cambió más que un épsilon. Evitar recomposiciones amplias (estado estable, claves, `remember`, `derivedStateOf`).
- Bitmaps pregenerados y cacheados (fondo, carro con efectos). Sin `blur` en tiempo real.
- Un solo árbol de composición para los tres modos; los cambios de modo reposicionan, no reconstruyen.
- Nada de red en el hilo principal; timeouts en toda E/S; sin `Thread.sleep`.
- Mientras la pantalla esté apagada: detener polling OBD, sondeos de ventanas y animaciones.
- Registro de eventos en archivo rotativo pequeño (máx. ~2 MB).

**Compatibilidad con el firmware:** no consumir toques multidedo del sistema (no cambiar exclusiones de gestos); respetar la cámara de reversa; no depender de Android 11+ (APIs de Wi-Fi/BT/almacenamiento = Android 10).

---

## 15. Recursos gráficos

- **Carro:** `pngwing_com.png` (2048 × 1360, fondo transparente, vista frontal 3/4 del Impreza negro). Pipeline: recortar al rectángulo de la silueta (canal alfa), redimensionar a ~1040 px de ancho (WebP/PNG), generar capa de luz de borde reducida, foco y brillo del piso. Punto del capó en la imagen original ≈ (700, 590) antes del recorte: úsalo como zona "capó" y calcula el resto proporcionalmente. Si no me lo adjuntan, crea una silueta provisional y pídeme el archivo.
- **Referencia visual:** `launcher_modo_base.png` (modo Base de noche). Diferencias que **mandan sobre la imagen**: botones de la columna **metalizados y sin marcos blancos**, **3 botones arriba y 3 abajo del botón Apps** (Wi-Fi y Bluetooth unidos en "Conexiones"), menos brillo alrededor del carro, **fondo más oscuro y vidrio más transparente**, **sin nombre de la app ni pastillas de fuentes** en el reproductor (en su lugar un botón Fuente), **barra de progreso y controles más grandes**, página 2 con accesos y mosaico "Ajustes del launcher".

---

## 16. Plan por hitos (criterios de aceptación)

| Hito | Contenido | Aceptación |
|---|---|---|
| **M0** | Proyecto Gradle, tema/tokens, fuentes, manifest HOME, `PROGRESO.md`, confirmar nombre y applicationId | Compila (o código revisado), se ve el fondo y arranca como launcher |
| **M1** | UI estática de Base (página 1 y 2), columna metálica, paneles de vidrio, noche y día, datos de ejemplo | Coincide con la referencia + cambios; sin saltos de layout |
| **M2** | Ajustes: DataStore, estructura completa del menú, saludo, fecha, día/noche automático, pico y placa | Los ajustes persisten y cambian la UI |
| **M3** | Medios: servicio de notificaciones, repositorio, panel funcional, selector de fuente, seek, radio y arranque de apps | Controla YouTube Music y la radio FM; estado vacío correcto |
| **M4** | OBD: interfaz, demo, ELM327 clásico y BLE, selector de variables, alertas y atenuado | Demo completa; conexión real con el adaptador |
| **M5** | Ventanas: cliente ADB local, Laboratorio de ventanas, modos Base/Multimedia/Mapa | Maps se coloca en su rectángulo y se cambia de modo; resultados anotados |
| **M6** | Conexiones y Zlink: mini panel, interruptores, estrategias de Zlink | El mini panel funciona; Zlink con al menos una estrategia validada o documentada |
| **M7** | Mantenimiento: odómetros, registros, recordatorios, SOAT/tecno, chips en encabezado | Alertas visibles en Base y en el botón Inicio |
| **M8** | Cajón de apps, editor de accesos, políticas de ventana por app | Mantener presionado cambia un acceso |
| **M9** | Rendimiento, robustez, respaldo/exportar, QA final, guía de instalación | Lista de verificación completa, sin crashes en 30 min de prueba |

**Pruebas:** emulador AVD API 29 horizontal 2000×1200 a 320 dpi para la UI; Modo demo de OBD; pruebas unitarias de pico y placa, recordatorios, odómetro y horario día/noche; el Laboratorio de ventanas para probar en el radio. Instalación: `adb install -r app-debug.apk` (por red `adb connect IP:PUERTO`).

---

## 17. Registro de avance y protocolo de reanudación

**Objetivo:** que, si se acaban los tokens, otro chat pueda retomar exactamente donde se quedó.

**Archivo `PROGRESO.md`** (en la raíz del proyecto; créalo en M0 y actualízalo al terminar **cada** archivo o tarea):

```
# PROGRESO — ImprezaLauncher
Última actualización: <fecha y hora> · Chat n.º <n>
## Estado general
Hito actual: M? — <nombre> · Hitos terminados: x/10
## Hitos
- [ ] M0 ... (estado: pendiente / en curso / hecho / bloqueado)
## Árbol de archivos (estado: completo / parcial / pendiente)
<ruta> — <estado> — <nota breve>
## Decisiones tomadas (con motivo)
## Suposiciones por validar en el radio
## Resultados de pruebas en el radio (pegados por Brayan)
## Problemas conocidos y deuda técnica
## Próximo paso exacto (UNA acción concreta)
## Prompt de reanudación (texto listo para pegar)
```

**Reglas:**
1. Al **final de cada respuesta** imprime un **PUNTO DE CONTROL** (≤ 25 líneas): hito actual, última tarea terminada, archivos creados o modificados en esta respuesta, supuestos nuevos y **próximo paso exacto**.
2. Nunca dejes un archivo a medias: si no cabe, divídelo en archivos más pequeños y termina la unidad. Antes de empezar un archivo grande, haz el punto de control.
3. Marca en `PROGRESO.md` los archivos como *completo* o *parcial*. Si estás en un entorno con herramientas de archivos, escribe los archivos y entrega el proyecto en **zip**; si no, entrega cada archivo completo en bloques de código con su ruta.
4. Cada vez que yo pegue resultados de pruebas en el radio, regístralos en la sección correspondiente antes de seguir.
5. No refactorices cosas terminadas salvo que sea imprescindible, y anota el motivo.

**Cómo se retoma en un chat nuevo:** pego (1) este documento, (2) el último `PROGRESO.md`, (3) el zip del proyecto o los archivos marcados "parcial". Tú debes: **a)** leer `PROGRESO.md`, **b)** resumirme en 5 líneas dónde nos quedamos, **c)** comprobar que los archivos recibidos coinciden con el árbol y avisarme de lo que falte, **d)** continuar en "Próximo paso exacto".

---

## 18. Pendientes y validaciones abiertas

- Código de OBDPulse (PIDs, protocolos, odómetro, variables de Subaru) → lo adjunto yo después.
- Prueba del redimensionado: `am task resize <ID> 188,24,1188,1176` y `am stack list` (pendiente de repetir con la sintaxis correcta).
- Causa exacta del arranque automático de Zlink: log de Bluetooth (pendiente) y pantalla de ajustes de Zlink.
- Frecuencia de la radio FM: notificación de la app o intents (pendiente).
- Paquete de Xuper; instalar Spotify.
- Puerto del ADB local (5555 o 9876) y persistencia tras reiniciar el radio.
- Área realmente utilizable de la pantalla (barra del sistema) y si las ventanas freeform dibujan barra de título.
- Estado de la sesión de `com.qf.musicplayer` (¿publica `MediaSession`?).

---

## 19. Qué debes hacer en tu primera respuesta

1. Resume en 8–10 líneas lo que entendiste (para que yo corrija).
2. Dime qué archivos te faltan (PNG del carro, referencia visual, código de OBDPulse) y qué puedes avanzar sin ellos.
3. Confirma nombre de la app y applicationId.
4. Empieza el **hito M0**: estructura del proyecto, archivos Gradle, tema, tokens de color y tipografía, manifest de launcher y `PROGRESO.md` inicial, cerrando con el **PUNTO DE CONTROL**.
