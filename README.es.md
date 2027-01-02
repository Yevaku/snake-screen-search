# Snake Screen Search (SSS)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner_dark.svg">
  <img alt="Snake Screen Search" src=".github/assets/banner_light.svg">
</picture>

<p align="center">
  <img alt="MIT license" src="https://img.shields.io/badge/license-MIT-8FB5F6">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-8FB5F6">
  <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-8FB5F6">
</p>

<p align="center">
  <a href="https://github.com/Yevaku/snake-screen-search/releases/latest/download/snake-screen-search-v0.1.3.apk">
    <img alt="Download APK" src="https://img.shields.io/badge/Download-APK-8FB5F6?style=for-the-badge&logo=android">
  </a>
  &nbsp;
  <a href="https://github.com/Yevaku/snake-screen-search/releases">Releases</a>
</p>

FOSS screen search, translation and text selection alternative to Circle to Search. Private, no telemetry, offline-first.

> **Note**: This is a personal weekend project I made to have a Circle to Search alternative on phones without Google. I didn't intend to make it public but I want to share it in case it's useful to others. I want to clarify that all of this project was made with AI, or "vibe-coded", if you don't like it being like that that's fine, I'm in a gray area on this topic and plus this was only a private project before.

## Capturas y GIFs

<!-- Añadir capturas/GIFs aquí: inicio, selección y búsqueda de palabra, selección y búsqueda de imagen, cambio de proveedores, exploración de resultados -->

## Características

- **Cápsula flotante**: burbuja en 4 posiciones, animación de entrada, menús desplegables conectados. Botón ocultable.
- **Activación**: pulsación sostenida, botón de inicio/gesto de asistente, pulsación larga en barra de gestos, o botón Assist. Captura de pantalla completa, sin barras del sistema.
- **OCR local (Tesseract)**: 100% offline. `tessdata_best` para ES/EN, `tessdata_fast` para el resto.
- **Selección por toque**: resalte de palabra con asas estilo Android. Toolbar: Copiar · Buscar · Traducir.
- **Lazo libre**: forma cerrada → recorte redimensionable (Copiar texto · Buscar imagen · Compartir). Línea abierta → selecciona palabras bajo el trazo.
- **Traducción local**: cápsula `origen → destino`, bloques por párrafo, diccionario offline ES↔EN en `assets/dict`. Sin red.
- **Búsqueda**: Texto (Google, DuckDuckGo, Wikipedia, Bing, Yandex, Brave, Mojeek) e Imágenes (Google/Lens, DuckDuckGo, Bing, Yandex inversa, Openverse, Wikimedia). El proveedor seleccionado es el único que se contacta. Resultados en pestañas Todo/Imágenes. Los recortes se pueden buscar con Google/Yandex (subida de imagen); los demás proveedores requieren texto. Compartir PNG vía selector del sistema.
- **Historial local con miniaturas**: miniaturas JPEG en `filesDir/history`, deduplicación por hash, limpieza al borrar.
- **Ajustes**: tarjetas por categoría (Activación, Búsqueda, Idiomas, Apariencia, Historial, Acerca de). Idioma de la app: catálogo de 249 idiomas.
- **Privacidad**: sin telemetría. Red solo al pulsar Buscar/Buscar imagen.

## Requisitos

- Android 8.0 (API 26)+. Android 11+ (API 30) para captura vía Accesibilidad.
- Permiso de superposición y Servicio de Accesibilidad de SSS.
- JDK 17 + Android SDK para compilar.

## Compilar e instalar

```bash
export JAVA_HOME="$HOME/.local/opt/jdk17"
export PATH="$JAVA_HOME/bin:$HOME/Android/Sdk/platform-tools:$PATH"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Tesseract4Android necesita JitPack la primera vez. Usa `--offline` después.

## Uso

1. Abre SSS, sigue la introducción (superposición + accesibilidad). Opcionalmente configura como asistente digital.
2. Activa SSS. Oculta el botón flotante si prefieres solo gestos.
3. Mantén pulsada la burbuja o usa el gesto de asistente para congelar la pantalla.
4. Toca una palabra o dibuja un lazo (texto → multi-selección, imagen → recorte).
5. Usa la cápsula de selección o la base (proveedor · búsqueda · traducir todo).
6. **X** cierra la captura; engranaje abre ajustes.

> Nota: algunas apps del sistema ocultan overlays de terceros; úsalo sobre launcher, navegador, lectores, etc.

## Privacidad

- La búsqueda en línea envía tu consulta y la URL del proveedor seleccionado a ese proveedor únicamente. La app no contacta automáticamente a Google, Bing, Yandex ni ningún otro motor cuando elegiste uno.
- Google web se carga en un WebView interno headless para que ejecute su JavaScript; solo se contacta a Google. Las redirecciones de los resultados se resuelven con una petición a Google; el sitio de destino solo se contacta cuando pulsas Abrir.
- Sin telemetría, analítica, cuentas ni informes de errores.
- OCR (Tesseract) y traducción (diccionario offline ES↔EN) se ejecutan localmente; sin red.
- Las miniaturas se descargan de la URL que devuelve el proveedor seleccionado (CDN del proveedor o host del resultado) al abrir la pestaña Imágenes.
- Historial y miniaturas permanecen en el dispositivo; están desactivados Android Auto Backup y la transferencia de dispositivos.
- Proveedor predeterminado: DuckDuckGo (texto e imágenes). Cámbialo en Ajustes → Búsqueda.

## Arquitectura

- **Kotlin + Jetpack Compose + Material 3 Expressive** (colores dinámicos, MaterialShapes, movimiento expresivo).
- **OverlayService**: ventana `TYPE_APPLICATION_OVERLAY` para cápsula y modo captura. OCR en hilo dedicado.
- **SssAccessibilityService**: captura (`takeScreenshot`, API 30+), lectura de nodos como respaldo, zona táctil de barra de gestos.
- **Asistente del sistema (`assist/`)**: servicio de interacción por voz + `SssAssistActivity` (ACTION_ASSIST).
- **OcrEngine**: Tesseract4Android (Apache 2.0), `tessdata_fast` en `assets/tessdata` (spa, eng, fra, deu, por, ita, rus).
- **LocalTranslator**: traducción offline ES↔EN, diccionarios en `assets/dict`, sin red.
- **SssPreferences**: SharedPreferences, historial JSON (máx. 30, nunca sale del dispositivo), miniaturas JPEG.

## Projects used

- [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) — Apache 2.0
- [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) — Apache 2.0
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — Apache 2.0
- [Material Components for Android](https://github.com/material-components/material-components-android) — Apache 2.0
- [AndroidX](https://developer.android.com/jetpack/androidx) — Apache 2.0
- [Kotlin](https://kotlinlang.org) — Apache 2.0

## Limitaciones conocidas

- Traducción local ES↔EN; no es un modelo neuronal.
- OCR cubre 7 idiomas; se pueden añadir más en `assets/tessdata`.
- Búsqueda de imágenes usa texto OCR como consulta; Google/Yandex también pueden buscar inversamente un recorte con subida de imagen; los demás proveedores requieren texto.
- Google puede devolver menos resultados por captcha/verificación o bloqueo; la app mostrará un mensaje y ofrecerá abrir el proveedor en el navegador. Google web se renderiza en un WebView interno para que ejecute su JavaScript; Google Imágenes puede necesitar desplazamiento/interacción para cargar imágenes diferidas.
- Yandex y Mojeek pueden no devolver resultados por una página de verificación/captcha o por bloqueo de peticiones automatizadas; la app mostrará un mensaje específico.
- Android < 14 usa `takeScreenshot` de pantalla completa; Android 14+ captura ventana en primer plano.
- Android < 11: sin captura de pantalla vía Accesibilidad.
- Apps que ocultan overlays de terceros no muestran la cápsula.

## Licencia

MIT. Ver [LICENSE](LICENSE).
Tesseract4Android y modelos `tessdata_fast` bajo Apache 2.0.