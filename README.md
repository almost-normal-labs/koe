# koe.

Teclado para Android 14 o posterior en dispositivos ARM64. La edición estándar incluye escritura por deslizamiento, diccionarios de español e inglés y dictado local.

[Descargar el APK estable](https://github.com/almost-normal-labs/koe/releases/latest)

## Actualizaciones

Abre Ajustes de koe. y toca la opción de actualizaciones. Al entrar en Ajustes, la app también comprueba GitHub si está activa la consulta automática y ya pasó el intervalo elegido. El valor inicial es de siete días. Android pide confirmación antes de instalar. También puedes agregar este repositorio a Obtainium.

El identificador de la edición estándar es `labs.almostnormal.koe`. Una variante con otro identificador se instala por separado. Conserva tu teclado anterior hasta comprobar que la nueva instalación funciona.

## Compilación

Usa JDK 17, Android SDK 36 y el Gradle Wrapper incluido. Configura ANDROID_HOME y ejecuta desde la raíz en Windows

    .\gradlew.bat assembleStandardRelease

El resultado se encuentra en app/build/outputs/apk/standard/release. Usa tu propia firma para compilaciones locales. Las claves de publicación están fuera de este repositorio.

## Créditos

Adaptación de [LeanType](https://github.com/LeanBitLab/LeanType) y [HeliBoard](https://github.com/Helium314/HeliBoard) por Almost Normal Labs. Esta edición modifica el teclado, los ajustes, los recursos de idioma, el dictado y la búsqueda de actualizaciones. Código bajo GPL-3.0-only según LICENSE. Se conservan los avisos de terceros en las fuentes y los archivos LICENSE.

- [LeanType Swipe Plugin](https://github.com/LeanBitLab/LeanType-Swipe-Plugin) 1.1.1 y paquetes de idioma de LeanType.
- [TinyASR](https://github.com/dkaraush/tinyasr), [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) y [Silero VAD](https://github.com/snakers4/silero-vad). Consulta tools/tinyasr para reconstruir el puente de dictado.
- Albert Sans y Dela Gothic One bajo SIL Open Font License.
