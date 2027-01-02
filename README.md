<img src="docs/banner.svg" width="100%" alt="koe. El teclado que también te escucha">

<p align="center">
  <a href="https://github.com/almost-normal-labs/koe/releases/latest"><b>Descargar para Android</b></a>
  &nbsp;·&nbsp; <a href="#privacidad">Privacidad</a>
  &nbsp;·&nbsp; <a href="#compilar">Compilar</a>
  &nbsp;·&nbsp; <a href="#créditos-y-licencia">Créditos</a>
</p>

*Koe* (声) es «voz» en japonés. Es un teclado en español e inglés con el que puedes escribir tocando, deslizar el dedo o hablar. El dictado ocurre en tu teléfono: el audio no sale de ahí.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/capturas/teclado-oscuro.png">
    <img src="docs/capturas/teclado-claro.png" width="460" alt="El teclado koe. con fila de números, ñ y micrófono">
  </picture>
</p>

## Qué hace

- **Te escucha.** Toca el micrófono y habla en español, inglés, italiano o portugués, sin conexión. El francés y el alemán se descargan aparte (32 MB).
- **Sigue tu dedo.** Desliza sobre las letras para escribir. Mantén el espacio para mover el cursor.
- **Se acomoda a ti.** Cambia el tamaño, divide el teclado, úsalo con una mano y ordena los botones de la barra.
- **Tiene dos caras.** El estilo koe., de papel, tinta y bermellón, o uno parecido al de Samsung. Ambos en claro y oscuro.

<p align="center">
  <img src="docs/capturas/ajustes.png" width="250" alt="Portada de los ajustes de koe.">
  &nbsp;&nbsp;&nbsp;
  <img src="docs/capturas/aspecto.png" width="250" alt="Ajustes de aspecto, con los estilos koe. y Parecido a Samsung">
</p>

## Instalar

Necesitas Android 14 o posterior y un teléfono ARM64.

1. Descarga el [APK más reciente](https://github.com/almost-normal-labs/koe/releases/latest) y ábrelo.
2. Abre koe. y sigue los dos pasos: encenderlo y elegirlo.
3. Conserva tu teclado anterior hasta comprobar que todo te funciona.

koe. busca versiones nuevas al abrir sus Ajustes, cada siete días si no cambias el intervalo. Android siempre te pide confirmación antes de instalar. También puedes agregar este repositorio a [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacidad

- Lo que koe. aprende se queda en el teléfono y no entra en las copias automáticas.
- El incógnito se activa solo en las ventanas privadas del navegador. También puedes elegir en qué apps usarlo.
- Con **Trabajar sin internet**, koe. no se conecta para nada. En ese modo tampoco descarga voces ni diccionarios.

## Compilar

Usa JDK 17, Android SDK 36 y el Gradle Wrapper incluido. Configura `ANDROID_HOME` y ejecuta desde la raíz, en Windows:

```powershell
.\gradlew.bat assembleStandardRelease
```

El resultado queda en `app/build/outputs/apk/standard/release`. Firma tus compilaciones con tu propia clave; las de publicación no están en este repositorio. El identificador de la edición estándar es `labs.almostnormal.koe`, y una variante con otro identificador se instala por separado.

## Créditos y licencia

koe. es una versión modificada de [LeanType](https://github.com/LeanBitLab/LeanType), que viene de [HeliBoard](https://github.com/Helium314/HeliBoard), OpenBoard y el teclado de Android. Cambia el teclado, los ajustes, los recursos de idioma, el dictado y la búsqueda de actualizaciones. Sus autores no participan en koe. ni lo patrocinan.

| Pieza | Para qué |
| :--- | :--- |
| [LeanType Swipe Plugin](https://github.com/LeanBitLab/LeanType-Swipe-Plugin) 1.1.1 | Escribir deslizando |
| Paquetes de idioma de LeanType | Diccionarios |
| [TinyASR](https://github.com/dkaraush/tinyasr) | Dictado. El puente se reconstruye desde [`tools/tinyasr`](tools/tinyasr) |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | Motor de voz |
| [Silero VAD](https://github.com/snakers4/silero-vad) | Saber cuándo hablas |
| Albert Sans y Dela Gothic One | Tipografías, bajo SIL Open Font License |

El código se publica bajo [GPL-3.0-only](LICENSE). Los avisos de terceros están en las fuentes y en los archivos `LICENSE-*`.

---

<p align="center"><sub>Hecho en México por <a href="https://github.com/almost-normal-labs">almost normal labs</a>. Todo es regular salvo una cosa.</sub></p>
