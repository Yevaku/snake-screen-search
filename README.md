# Snake Screen Search (SSS)

**Alternativa FOSS a Circle to Search: OCR local, selección de texto, traducción en pantalla, búsqueda de texto e imágenes por lazo (lasso), sin telemetría ni servicios de Google.**

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-26%2B-green.svg)](https://developer.android.com)
[![FOSS](https://badges.fossy.co/foSS.svg)](https://github.com/tvktvyk/foSS)

## Características

- **Cápsula flotante**: burbuja en las 4 posiciones configurables (por defecto abajo). Se puede **ocultar el botón flotante** y dejar solo el atajo del asistente o la barra de gestos.
- **Activación por pulsación sostenida** (600 ms por defecto, configurable), **botón de inicio / gesto de asistente**, **pulsación larga de la barra de gestos** o botón Assist. Bloquea la orientación original al capturar y trabaja sobre la captura estática.
- **OCR 100 % local con Tesseract**: modelos `tessdata_best` para español e inglés y `tessdata_fast` para el resto; preprocesado (gris, inversión de tema oscuro y escala) y filtros de confianza. Palabras con rectángulos, resaltado y **asas de selección nativas** arrastrables.
- **Selección por toque**: una palabra se resalta y muestra asas estilo selección de Android que se pueden arrastrar para ampliar; toolbar con **Copiar · Buscar · Traducir**.
- **Lazo (lasso) libre**:
  - alrededor de texto → selecciona las palabras encerradas;
  - sobre una zona sin texto → **recuadro redimensionable** con 4 asas para **Copiar texto · Buscar imagen · Compartir**; la búsqueda de imagen envía el recorte (Yandex) o usa el texto de la zona.
- **Traducción en la propia pantalla**: al pulsar Traducir la cápsula cambia a modo idiomas `origen → destino` (auto/detectado o elegido) con listas verticales; traduce todos los bloques detectados, ajusta tamaño y posición para encajar en el texto original y restaura el original al salir. Usa traducción HTTPS explícita con fallback al diccionario local ES↔EN.
- **Búsqueda**:
  - Texto: DuckDuckGo, Wikipedia, Bing, Brave y Mojeek; selector vertical desplegable desde la insignia de la cápsula.
  - Imágenes: DuckDuckGo, Bing, Yandex, Openverse y Wikimedia Commons (búsqueda por recorte en Yandex); el selector cambia automáticamente a proveedores de imagen al buscar una imagen.
  - Resultados grandes en la cápsula con pestañas **Todo / Imágenes / Web**; al tocar se abren en el navegador.
  - Recortes sin texto OCR: se comparten como PNG mediante el selector del sistema.
- **Ajustes completos en tarjetas por categorías**: Activación y cápsula (incluye botón flotante y asistente), Búsqueda, Idiomas, Apariencia, Historial local y Acerca de. La introducción tiene 5 pasos con iconos demostrativos y botones Atrás/Siguiente fijos.
- **Selector de idiomas en la cápsula** y detección del idioma del sistema para OCR y traducción por defecto.
- **Privacidad**: sin telemetría ni Google Services. El OCR es local; la red solo se usa cuando el usuario pulsa **Buscar**, **Buscar imagen** o **Traducir** (la traducción cae al diccionario local si no hay red).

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
- **TranslationClient / LocalTranslator**: traducción explícita HTTPS (MyMemory) con fallback local offline ES↔EN y detección de idioma; punto de extensión para un modelo neuronal libre (p. ej. Marian/ONNX).
- **SssPreferences**: SharedPreferences para configuración e historial local (máx. 30 entradas, nunca sale del dispositivo).

## Limitaciones conocidas

- La traducción usa un servicio HTTPS público explícito con fallback a diccionario local ES↔EN; sin red la calidad offline es limitada. En dispositivos con `restricted_networking_mode=1` puede ser necesario permitir red a SSS o desactivar el modo restringido.
- El OCR incluido cubre siete idiomas; se pueden añadir más `*.traineddata` en `assets/tessdata` y registrarlos en `OcrLanguage`.
- La búsqueda de imágenes usa el texto OCR de la zona como consulta en el proveedor de imágenes elegido (no hay subida reversa de imágenes ni servicios propietarios).
- En Android < 11 no está disponible la captura de pantalla de Accesibilidad.
- Las apps que ocultan overlays de terceros no muestran la cápsula.

## Roadmap

Consulta [PROJECT_ROADMAP.md](PROJECT_ROADMAP.md) y [TECHNICAL_SPEC.md](TECHNICAL_SPEC.md).

## Licencia

Este proyecto está licenciado bajo la Licencia MIT - ver [LICENSE](LICENSE).
Tesseract4Android y los modelos `tessdata_fast` se distribuyen bajo Apache 2.0.
