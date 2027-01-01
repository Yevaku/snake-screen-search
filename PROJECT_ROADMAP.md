# Snake Screen Search (SSS) - Project Roadmap

> Estado actual: fase 2 funcional y verificada en dispositivo (OCR local, selección por toque y lazo, traducción in-place, búsqueda de texto/imagen con resultados en la cápsula, selector de idiomas, detección del idioma del sistema, ajustes por categorías en tarjetas, onboarding Expressive y activación por botón de inicio/gestos). Pendiente principal: traducción neuronal local, más idiomas OCR, pruebas en más dispositivos y publicación.

## Fase 1: Fundamentos (Mes 1-2)
### Objetivos
- [x] Estructura base del proyecto en Kotlin + Jetpack Compose
- [x] Sistema de overlay/float sobre otras aplicaciones
- [x] Capsula básica en posición derecha (configurable)
- [x] Activación por presión sostenida
- [x] Detectar y resaltar texto en pantalla (OCR local Tesseract)
- [x] Botones básicos: Traducir, Buscar, Copiar

### Entregables
- [ ] Repositorio GitHub inicial (pendiente de publicar)
- [x] Aplicación instalable que muestra la capsula
- [x] Detección básica de texto
- [x] Traducción local simple (diccionario ES↔EN offline; pendiente modelo neuronal)

## Fase 2: Funcionalidades Core (Mes 3-4)
### Objetivos
- [x] Selección de posición de capsula (4 direcciones)
- [x] Detección de idioma del sistema
- [x] Opciones de selector de idiomas en capsula (y en Ajustes)
- [x] Expansión de capsula con resultados (texto e imágenes en la cápsula; se abren en el navegador al tocar)
- [x] Proveedores de búsqueda de imágenes (DuckDuckGo, Yandex, Bing)
- [x] Selección de área con dedo para búsqueda de imágenes (lazo + recorte)

### Entregables
- [x] Capsula configurable en 4 posiciones
- [x] Menú de selección de idiomas
- [x] Expansión de capsula hacia arriba/abajo con resultados
- [x] Integración con al menos un proveedor de imágenes
- [x] Selección de área para búsqueda de imágenes

### Ajustes finos de interacción, idiomas y localización (fase 2)
- [x] Lazo cerrado = siempre recorte de imagen; línea abierta = selección de palabras bajo el trazo
- [x] Captura de pantalla completa sin barras del sistema (ventana en primer plano en Android 14+; sin recortar el bitmap)
- [x] Menús desplegables de la cápsula conectados a la propia cápsula (proveedores e idiomas)
- [x] Animación de apertura: círculo asciende desde abajo, se expande a cápsula y luego se revela la captura
- [x] Traducción 100 % local (diccionario ES↔EN ampliado y frases; sin red) y agrupación por párrafos
- [x] Proveedores Google para texto e imagen con respaldos anti-bot (Google News RSS/Books/Bing; Bing/Yandex Images; Yandex inverso); Yandex texto; catálogo de 249 idiomas en traducción
- [x] Idioma de la app con catálogo de 249 idiomas y traducciones de interfaz por idioma
- [x] Compatibilidad de barra de gestos ampliada (Samsung/One UI/A55: detección de modo, insets, tecla Home)
- [x] Correcciones de la ronda de pruebas en A52/A55: menús por encima de resultados y anclados al cerrar, Google texto/imagen operativos, búsqueda de imagen sin texto, historial con miniaturas de recortes, captura sin barra de estado y animación de apertura según visibilidad del botón

### Precisión de OCR, selección, traducción y búsqueda (fase 2)
- [x] OCR con `tessdata_best` (es/en), preprocesado de tema oscuro, escala y filtros de confianza
- [x] Selección de texto estilo Android con resaltado y asas arrastrables
- [x] Recuadro de imagen redimensionable con 4 asas y búsqueda por recorte (Yandex)
- [x] Traducción in situ asíncrona con ajuste de tamaño/posición y modo idiomas origen → destino en la cápsula
- [x] Selector vertical de proveedores en cápsula; 5 proveedores de texto y 5 de imagen; cambio automático a imagen
- [x] Panel grande de resultados con pestañas Todo / Imágenes
- [x] Activación manteniendo pulsada la barra de gestos; cápsula por defecto abajo; orientación bloqueada en captura
- [x] Animaciones expresivas de apertura/cierre y limpieza de textos innecesarios

### Interfaz Expressive y activación por asistente (fase 2)
- [x] Interfaz vertical basada en tarjetas con ajustes organizados por categorías (Activación, Búsqueda, Idiomas, Apariencia, Historial, Acerca de)
- [x] Onboarding de 5 pasos con ilustraciones demostrativas, botones Atrás/Siguiente fijos abajo y animaciones Material Expressive
- [x] Uso de Material 3 Expressive: MaterialShapes, ButtonGroup/ToggleButton, LoadingIndicator, MotionScheme y colores dinámicos
- [x] Activación mediante el asistente del sistema (pulsación larga de Inicio o gesto de asistente) con VoiceInteractionService y rol ASSISTANT
- [x] Opción para ocultar el botón flotante y dejar solo el atajo de Inicio/gestos (o Assist)
- [x] Fallback al selector de asistente digital del sistema cuando el fabricante no permite solicitar ROLE_ASSISTANT desde la app
- [x] La cápsula se oculta mientras la propia interfaz de SSS está en primer plano

## Fase 3: Búsqueda de Texto y Refine (Mes 5-6)
### Objetivos
- [x] Proveedores de búsqueda de texto (Web, Wikipedia)
- [x] Modo búsqueda de texto vs búsqueda de imágenes
- [x] Historial local de búsquedas
- [x] Ajustes de tiempo de presión
- [x] Mejoras de UI/UX y Material You styling
- [x] Skip en startup, pantalla de bienvenida

### Entregables
- [x] Startup completo con pantalla de bienvenida
- [x] Configuración de proveedores por defecto
- [x] Historial local guardado en el dispositivo
- [x] Interfaz refinada con Material You

## Fase 4: Configuración y Avanzado (Mes 7-8)
### Objetivos
- [x] Gestión completa de idiomas (detección automática ES/EN, OCR en 7 idiomas y destino de traducción)
- [x] Ajustes avanzados: apariencia, general
- [x] Histórico de búsquedas con limpieza
- [x] Optimización de rendimiento (precalentamiento de OCR, recorte y pintado ligeros)
- [ ] Testing en diferentes dispositivos

### Entregables
- [x] Panel de ajustes completo
- [x] Gestión de idiomas con persistencia
- [ ] Optimización y bug fixes (continuo)
- [x] Documentación de usuario (README)

## Fase 5: Estabilización y Publicación (Mes 9)
### Objetivos
- [ ] Testing beta cerrada
- [ ] Recolección de feedback
- [ ] Corrección de bugs críticos
- [ ] Publicación en F-Droid o Google Play Store (opcional)
- [x] Licencia MIT/Apache 2.0
- [x] README y documentación completa
- [x] Integrar GitHub

### Entregables
- [ ] Versión 1.0 estable
- [ ] Repositorio público en GitHub (por decisión del usuario, aún no)
- [x] Documentación de uso y contribución
- [ ] Comunidad inicial
