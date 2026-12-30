# Dictado local de Koe

TinyASR identifica el idioma al inicio de cada dictado con TinyLID. Incluye español, inglés, italiano y portugués en un solo modelo. La descarga opcional de francés y alemán añade ambos idiomas a la detección y al selector manual. Si no se identifica voz, el idioma de respaldo es español. La selección manual omite la detección. El micrófono requiere permiso. Parakeet se descarga y activa en Ajustes avanzados. Cambiar de motor conserva la selección de TinyASR y los modelos descargados.

## Compilación

El APK ARM64 usa la biblioteca de app/src/main/jniLibs/arm64-v8a y los modelos de app/src/main/assets/tinyasr. Para reconstruir la biblioteca con Linux, Rust y el NDK de Android, define ANDROID_NDK_HOME y ejecuta bash tools/tinyasr/build.sh. El script fija la revisión de TinyASR y también genera la biblioteca x86_64 para pruebas. Gradle limita el APK a ARM64. Android elimina la extensión .gz al empaquetar los tres archivos del modelo.

La variante personal con predicción neuronal se compila en Windows con gradlew.bat assembleStandardRelease -Ppersonal -Pneuronal. Conserva la firma de la instalación de destino al firmar el APK. La fuente de emojis de uso personal no se incluye en el repositorio público.

## Prueba de integración

Smoke.java se compila por separado contra las clases de la aplicación y android.jar. Convierte solo Smoke.class a DEX con D8. En un emulador Android 15 x86_64, coloca koe.apk, smoke.jar, libkoetiny.so para x86_64 y test.pcm en el mismo directorio de prueba. El audio debe ser PCM mono de 16 kHz, entero de 16 bits little-endian. Ejecuta desde ese directorio en adb shell con los archivos de código de solo lectura.

    CLASSPATH="$PWD/koe.apk:$PWD/smoke.jar" LD_LIBRARY_PATH="$PWD" app_process / labs.almostnormal.koe.Smoke

La prueba lee los modelos del APK, invoca los métodos nativos de Modelo y muestra el número de actualizaciones y el resultado final. No prueba la captura de micrófono ni la interfaz del teclado.
