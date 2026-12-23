# Guía de compilación e instalación — ImprezaLauncher

## 1. Subir este proyecto a GitHub (repositorio aparte de OBD2)
1. Crea un repositorio nuevo y vacío en GitHub (por ejemplo `ImprezaLauncher`).
2. Verifica que `OBD2-APP-main/` esté excluido (ya figura en `.gitignore`).
3. En la carpeta raíz `D:\Documents\Programas\Desarrollos\LauncherCarro`:
   ```powershell
   git add .
   git commit -m "Implementar ImprezaLauncher M0-M9"
   git branch -M main
   git remote add origin https://github.com/TU_USUARIO/ImprezaLauncher.git
   git push -u origin main
   ```

## 2. Compilar y descargar el APK desde GitHub Actions
1. Entra a tu repositorio en GitHub → pestaña **Actions**.
2. El flujo **Android build** ejecutará `gradle testDebugUnitTest assembleDebug` automáticamente.
3. Cuando finalice en verde, abre la ejecución y descarga el artefacto **`ImprezaLauncher-debug`**.
4. Descomprime el `.zip` para obtener `app-debug.apk`.

## 3. Instalar en el radio TS10 (Android 10, 2000×1200)
Con el PC y el radio en la misma red Wi-Fi:
```powershell
adb connect 192.168.0.116:9876
adb install -r app-debug.apk
```
*(Si usas puerto `5555`, conecta a `IP:5555`.)*

## 4. Configuración recomendada en el primer arranque
1. **Pantalla de inicio predeterminada:** al pulsar el gesto/botón de inicio del sistema, elige **ImprezaLauncher → Siempre** (los launchers de fábrica siguen accesibles desde el cajón de **Apps**).
2. **Acceso a notificaciones:** en Ajustes → Diagnóstico (o en el asistente inicial), habilita **Control multimedia ImprezaLauncher** para controlar YouTube Music y la Radio FM.
3. **Ubicación y almacenamiento:** concede permisos de ubicación (requeridos en Android 10 para mostrar el SSID Wi-Fi y respaldo GPS del odómetro) y almacenamiento (para exportar/importar respaldos JSON en Descargas).
4. **Optimización de batería:** marca **No optimizar** para que el firmware no cierre el servicio OBD/medios.
5. **ADB local (para ventanas freeform y controles avanzados):**
   - Entra a **Ajustes del launcher → Diagnóstico y acerca de → Probar conexión ADB local**.
   - El radio mostrará el diálogo de autorización RSA: marca **Permitir siempre** y acepta.
   - Si el puerto local es `9876` en lugar de `5555`, cámbialo en **Ajustes → Conexiones y Zlink**.
6. **Laboratorio de ventanas (M5):** prueba `Consultar tareas` y `Redimensionar` en **Diagnóstico** para calibrar los desfases de borde (px) si el firmware dibuja barra de título en freeform.
7. **Zlink / Android Auto:** la protección contra inicio automático viene **desactivada por defecto** y es reversible. Mantén presionado **Zlink** para probar las estrategias disponibles y anota en `PROGRESO.md` cuál funciona mejor en tu radio.
