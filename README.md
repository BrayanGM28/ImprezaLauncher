# LauncherCarro

Aplicacion Android nativa en Kotlin. El proyecto se compila en GitHub Actions, sin
necesidad de instalar Android Studio en el equipo.

## Estructura

- `app/src/main/java/`: codigo Kotlin de la aplicacion.
- `app/src/main/res/`: layouts y recursos Android.
- `app/src/main/AndroidManifest.xml`: configuracion y registro como aplicacion de inicio.
- `app/build.gradle`: identificador, SDK y version de la aplicacion.
- `.github/workflows/android.yml`: compilacion automatica y publicacion del APK como artefacto.

## Compilacion en GitHub

Al subir cambios a la rama `main` o abrir un pull request, GitHub Actions instala
Java y el SDK de Android, y compila la variante de depuracion. El archivo
`app-debug.apk` queda disponible en los artefactos de la ejecucion del workflow.

Para instalarlo, descarga el artefacto desde la ejecucion de GitHub Actions,
descomprime el archivo y abre el APK en el dispositivo Android. Para distribuir
versiones de produccion habra que configurar la firma de la aplicacion y su
publicacion en GitHub Releases o Google Play.

## Aplicacion de inicio

La actividad principal se registra como aplicacion de inicio (`HOME`) y tambien
como aplicacion normal (`LAUNCHER`). En dispositivos compatibles, Android permite
seleccionarla como pantalla de inicio predeterminada. El proyecto es una base
inicial: todavia no incluye funcionalidades especificas para el automovil.
