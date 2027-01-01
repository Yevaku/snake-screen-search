# Snake Screen Search (SSS) - Technical Specifications

## Stack Tecnológico
- **Lenguaje**: Kotlin 2.0.21 (JDK 17)
- **UI**: Jetpack Compose con Material 3 Expressive (`compose-bom:2025.12.00`, `material3:1.5.0-alpha10`)
- **Target**: Android 8.0+ (API 26, `minSdk = 26`); `compileSdk`/`targetSdk = 35`
- **Build System**: Gradle 8.7 (Kotlin DSL), AGP 8.6.1
- **OCR**: Tesseract4Android 4.8.0 (Apache 2.0), modelos locales en `assets/tessdata`
- **Red**: `HttpURLConnection` nativo; sin SDK propietario ni servicios de Google

## Permisos Necesarios
- `SYSTEM_ALERT_WINDOW` (overlay/float)
- `BIND_ACCESSIBILITY_SERVICE` en `SssAccessibilityService` (captura y lectura de pantalla; el usuario lo activa en Ajustes del sistema)
- `INTERNET` (solo para búsquedas explícitas del usuario; la app funciona sin red)
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` (cápsula flotante)
- `POST_NOTIFICATIONS` (notificación del servicio en Android 13+)
- Roles/servicios de asistente: `BIND_VOICE_INTERACTION`, `BIND_RECOGNITION_SERVICE`, `ACTION_ASSIST`

## Arquitectura de Componentes

### 1. Overlay Service (`overlay/OverlayService.kt`)
- `TYPE_APPLICATION_OVERLAY` para cápsula flotante y modo captura
- Cápsula en 4 posiciones (`CapsulePosition`), ocultable (`floatingCapsuleVisible`)
- `SnapshotOverlay` congela la pantalla y muestra la captura; OCR en hilo dedicado (`sss-ocr`)

### 2. Captura y texto (`accessibility/`, `ocr/`)
- `SssAccessibilityService`: en Android 14+ usa `takeScreenshotOfWindow` (ventana en primer plano); en API 30–33 `takeScreenshot` de pantalla completa
- Zona táctil de accesibilidad sobre la barra de gestos (`GestureBarTouchView`)
- `OcrEngine`: Tesseract local, `tessdata_best` para `spa`/`eng` y `tessdata_fast` para `deu`/`fra`/`ita`/`por`/`rus`; preprocesado gris/inversión/escala y confianza mínima 55
- Selección por toque y por lazo (`SnapshotState`/`SnapshotOverlay`)

### 3. Traducción (`translation/`)
- 100 % local ES↔EN con diccionarios en `assets/dict/*.tsv` (`LocalTranslator`)
- Agrupación por párrafos y sustitución in situ (`TranslationPatch`); sin red
- Idiomas origen/destino con catálogo de 249 idiomas (`i18n/LanguageCatalog.kt`)

### 4. Búsqueda (`search/`)
- Proveedores de texto: Google, DuckDuckGo, Wikipedia, Bing, Yandex, Brave, Mojeek
- Proveedores de imagen: Google/Lens, DuckDuckGo, Bing, Yandex (subida e inversa), Openverse, Wikimedia
- `SearchClient` consulta HTML/JSON/RSS con `HttpURLConnection` solo al pulsar Buscar/Buscar imagen
- Resultados en panel con pestañas Todo/Imágenes

### 5. Configuración y datos (`prefs/`)
- `SssPreferences`: `SharedPreferences` (JSON para el historial, máx. 30 entradas)
- Miniaturas JPEG en `filesDir/history` con nombre SHA-256 para deduplicar
- `allowBackup="false"`: Auto Backup y transferencia entre dispositivos desactivados para que el historial nunca salga del dispositivo
- Preferencias: posición y visibilidad de cápsula, tiempo de pulsación, proveedores, idiomas, tema, idioma de interfaz, onboarding

## Flujo de Interacción

### Activación
1. Pulsación sostenida en la cápsula flotante (tiempo configurable, 300–2000 ms), pulsación larga en la barra de gestos o atajo de asistente (Inicio/gestos/Assist)
2. Se captura la pantalla y se abre el modo captura a pantalla completa
3. OCR local en segundo plano; al terminar se habilitan las palabras seleccionables

### Selección y acciones
- Toque en una palabra (o línea abierta sobre texto) → selección con asas; toolbar Copiar · Buscar · Traducir
- Lazo cerrado → recorte rectangular redimensionable (Copiar texto · Buscar imagen · Compartir)
- Cápsula base: proveedor · búsqueda · traducir todo; selector de proveedor y de idioma integrados en la cápsula

### Traducción
- Modo traducción con idioma origen (automático o explícito) y destino; traduce párrafos y sustituye el texto sobre la captura

### Búsqueda de imagen
- Con texto OCR como consulta o, si no hay texto, búsqueda inversa por recorte (Google/Yandex); respaldo Yandex

## Almacenamiento Local
- Configuración e historial en `SharedPreferences` (JSON)
- Miniaturas de recortes en `filesDir/history`
- Copias de seguridad y transferencia del sistema desactivadas
- Sin base de datos SQLite/Room

## Consideraciones de Rendimiento
- OCR y traducción on-device; OCR precalentado al iniciar el servicio
- Respeto de animaciones reducidas (`ANIMATOR_DURATION_SCALE = 0`)
- Captura bloqueada en orientación para alinear coordenadas OCR y overlay

## Material You Integration
- Colores dinámicos en Android 12+ (`dynamicLightColorScheme`/`dynamicDarkColorScheme`)
- `MaterialExpressiveTheme` con `MotionScheme.expressive()`, `MaterialShapes`, `LoadingIndicator` y `HorizontalFloatingToolbar`
- Temas claro/oscuro/sistema en la interfaz principal; modo captura siempre oscuro
