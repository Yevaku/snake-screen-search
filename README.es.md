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

FOSS screen search, translation and text selection alternative to Circle to Search. Private, no telemetry, offline-first.

## Capturas y GIFs

<!-- Añadir capturas/GIFs aquí: inicio, selección y búsqueda de palabra, selección y búsqueda de imagen, cambio de proveedores, exploración de resultados -->

> **Note**: This is a personal weekend project I made to have a Circle to Search alternative on phones without Google. I didn't intend to make it public but I want to share it in case it's useful to others. I want to clarify that all of this project was made with AI, or "vibe-coded", if you don't like it being like that that's fine, I'm in a gray area on this topic and plus this was only a private project before.

## Características

- **Cápsula flotante**: burbuja en las 4 posiciones configurables (por defecto abajo), con **animación de entrada** (círculo que asciende desde abajo y se expande hasta la cápsula) y menús desplegables **conectados** a la propia cápsula que se dibujan por encima de los resultados y permanecen anclados al cerrarse. Se puede ocultar el botón y dejar solo el atajo del asistente o la barra de gestos; con el botón oculto, la cápsula entra desde fuera de la pantalla por abajo.
- **Activación** por pulsación sostenida, **botón de inicio / gesto de asistente**, **pulsación larga de la barra de gestos** (compatible con One UI/Samsung y AOSP) o botón Assist. La captura es de pantalla completa sin barras del sistema (sin recortar el bitmap), bloquea la orientación original y se revela tras la animación de entrada.
- **OCR 100 % local con Tesseract**: modelos `tessdata_best` para español e inglés y `tessdata_fast` para el resto; preprocesado (gris, inversión de tema oscuro y escala) y filtros de confianza. Solo se usan cajas del OCR (no de accesibilidad) para evitar detecciones falsas.
- **Selección por toque**: una palabra se resalta y muestra asas estilo selección de Android que se pueden arrastrar para ampliar; toolbar con **Copiar · Buscar · Traducir**.
- **Lazo (lasso) libre**:
  - forma **cerrada** (círculo/recuadro aunque no sea perfecto) → **siempre** captura la zona como **recuadro redimensionable** con 4 asas para **Copiar texto · Buscar imagen · Compartir**, aunque contenga texto;
  - **línea abierta** sobre texto → selecciona las palabras que quedan justo debajo/tocadas por el trazo.
- **Traducción 100 % local en pantalla**: al pulsar Traducir la cápsula cambia a `origen → destino` con listas conectadas; traduce bloques por párrafo, ajusta tamaño/posición para cubrir el texto original y se restaura al salir. Sin red: diccionario offline ES↔EN ampliado (miles de palabras y frases) en `assets/dict`.
- **Búsqueda**:
  - Texto: **Google** (con respaldo automático Google News RSS / Google Books / Bing si el HTML directo devuelve un muro anti-bot), DuckDuckGo, Wikipedia, Bing, Yandex, Brave y Mojeek.
  - Imágenes: **Google** (incluye subida a Lens), DuckDuckGo, Bing, Yandex (búsqueda inversa por recorte), Openverse y Wikimedia Commons; Google Images usa Bing/Yandex como respaldo si el HTML directo no devuelve resultados.
  - Selector vertical conectado a la cápsula; cambia automáticamente a proveedores de imagen al buscar una imagen.
  - Resultados grandes con pestañas **Todo / Imágenes**; al tocar se abren en el navegador.
  - Los recortes se pueden buscar **sin escribir texto** (subida directa o búsqueda inversa Yandex) y compartir como PNG mediante el selector del sistema.
  - **Historial local con miniaturas**: las búsquedas de imagen guardan una miniatura JPEG del recorte en `filesDir/history`, con deduplicación por hash y limpieza al borrar/recortar el historial; las entradas antiguas en formato de texto siguen siendo legibles.
- **Ajustes por categorías** en tarjetas: Activación y cápsula, Búsqueda, Idiomas, Apariencia (incluye **idioma de la app**), Historial y Acerca de.
- **Idioma de la app**: catálogo de 249 idiomas (por defecto sigue el idioma del sistema) con traducciones de interfaz en `assets/i18n`.
- **Listas de idiomas OCR/traducción** ampliadas a todo el catálogo; detección del idioma del sistema.
- **Privacidad**: sin telemetría. OCR y traducción son 100 % locales; la red solo se usa al pulsar **Buscar** o **Buscar imagen** con un proveedor explícito.

## Requisitos

- Android 8.0 (API 26) o superior. **Android 11+ (API 30)** para captura de pantalla vía Accesibilidad.
- Permiso de superposición (*Aparecer encima de otras apps*).
- Servicio de Accesibilidad de SSS (captura de pantalla bajo demanda).
- JDK 17 y Android SDK para compilar.

## Compilar e instalar

```bash
export JAVA_HOME="$HOME/.local/opt/jdk17"
export PATH="$JAVA_HOME/bin:$HOME/Android/Sdk/platform-tools:$PATH"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

La descarga de Tesseract4Android requiere acceso a JitPack la primera vez (`settings.gradle.kts`). Para compilaciones posteriores puede usarse `--offline`.

## Uso

1. Abre SSS y sigue la introducción (permisos de superposición y accesibilidad). Opcionalmente configura SSS como asistente digital (botón de inicio / gesto de asistente).
2. Activa SSS. Puedes ocultar el **botón flotante** si prefieres usar solo el atajo de inicio/gestos.
3. Mantén pulsada la burbuja, usa el botón de inicio/gesto de asistente o el botón Assist para congelar la pantalla.
4. **Toca una palabra** para seleccionarla o **dibuja un lazo**:
   - lazo sobre texto → selección de varias palabras;
   - lazo sobre una imagen/zona → recorte para buscar o compartir.
5. Usa la cápsula de selección (copiar/buscar/traducir/compartir) o la cápsula base (proveedor · barra de búsqueda · traducir todo).
6. La **X** cierra el modo captura; el engranaje abre los ajustes.

> Nota: algunas apps del sistema (p. ej. Ajustes de Android) ocultan overlays de apps no del sistema; úsalo sobre el launcher, navegador, lectores, etc.

## Arquitectura

- **Kotlin + Jetpack Compose + Material 3 Expressive** con colores dinámicos (Material You), `MaterialShapes`, `ButtonGroup`/`ToggleButton`, `LoadingIndicator`, movimiento expresivo y soporte de animaciones reducidas. Ajustes en tarjetas verticales por categorías y onboarding ilustrado.
- **OverlayService**: ventana `TYPE_APPLICATION_OVERLAY` para la cápsula y el modo captura; OCR en hilo dedicado. Respeta el botón flotante oculto y se oculta mientras la interfaz propia de SSS está en primer plano.
- **SssAccessibilityService**: captura de pantalla (`takeScreenshot`, API 30+), lectura de nodos como respaldo y zona táctil de la barra de gestos (pulsación larga abre SSS; deslizar arriba reenvía Inicio/Recientes).
- **Asistente del sistema (`assist/`)**: `SssVoiceInteractionService`, sesión y `SssAssistActivity` (ACTION_ASSIST) para activar SSS con la pulsación larga de Inicio o el gesto de asistente. Si el fabricante no permite solicitar el rol desde la app, se abre el selector de asistente digital del sistema.
- **OcrEngine**: Tesseract4Android (Apache 2.0) con `tessdata_fast` en `assets/tessdata` (`spa`, `eng`, `fra`, `deu`, `por`, `ita`, `rus`), PSM sparse text y filtro de confianza.
- **LocalTranslator**: traducción offline ES↔EN con diccionarios en `assets/dict` (miles de palabras/frases), detección de idioma y ajuste de texto; sin peticiones de red.
- **SssPreferences**: SharedPreferences para configuración e historial local en JSON (máx. 30 entradas, nunca sale del dispositivo), con miniaturas JPEG de recortes y compatibilidad con el formato anterior.

## Projects used

- [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) — Apache 2.0
- [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) — Apache 2.0
- [ML Kit Text Recognition](https://developers.google.com/ml-kit/vision/text-recognition) — Google ML Kit (proprietary SDK)
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — Apache 2.0
- [Material Components for Android](https://github.com/material-components/material-components-android) — Apache 2.0
- [AndroidX](https://developer.android.com/jetpack/androidx) — Apache 2.0
- [Kotlin](https://kotlinlang.org) — Apache 2.0

## Limitaciones conocidas

- La traducción es local y offline; el diccionario ES↔EN cubre vocabulario y frases frecuentes, pero no es un modelo neuronal y la calidad en textos largos es limitada. Las listas incluyen todos los idiomas del catálogo para futuras ampliaciones locales.
- El OCR incluido cubre siete idiomas; se pueden añadir más `*.traineddata` en `assets/tessdata` y registrarlos en `OcrLanguage`.
- La búsqueda de imágenes usa el texto OCR de la zona como consulta cuando existe; si no hay texto, usa búsqueda inversa por recorte (Google Lens si está disponible o Yandex como respaldo), sin SDK ni servicios propietarios.
- En Android < 14 la captura usa `takeScreenshot` de pantalla completa (API 30+); en Android 14+ se captura la ventana en primer plano a tamaño completo para excluir las barras del sistema sin recortar la imagen.
- En Android < 11 no está disponible la captura de pantalla de Accesibilidad.
- Las apps que ocultan overlays de terceros no muestran la cápsula.

## Roadmap

Consulta [PROJECT_ROADMAP.md](PROJECT_ROADMAP.md) y [TECHNICAL_SPEC.md](TECHNICAL_SPEC.md).

## Licencia

Este proyecto está licenciado bajo la Licencia MIT - ver [LICENSE](LICENSE).
Tesseract4Android y los modelos `tessdata_fast` se distribuyen bajo Apache 2.0.
