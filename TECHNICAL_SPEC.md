# Snake Screen Search (SSS) - Technical Specifications

## Stack Tecnológico
- **Lenguaje**: Kotlin
- **UI**: Jetpack Compose con Material You
- **Target**: Android 21+ (API 21)
- **Build System**: Gradle/Kotlin DSL

## Permisos Necesarios
- `SYSTEM_ALERT_WINDOW` (for overlay/float)
- `ACCESSIBILITY_SERVICE` (for screen reading/texto detection)
- `READ_PHONE_STATE` (opcional, para contexto)
- INTERNET (solo para búsquedas explícitas, no obligatorio)

## Arquitectura de Componentes

### 1. Overlay Service
- Servicio de primera clase que dibuja sobre todas las aplicaciones
- Usa `WindowManager` con `TYPE_APPLICATION_OVERLAY`
- Maneja la capsula flotante y animaciones

### 2. Text Detection Module
- **OCR Local**: Usar Tesseract-Android o ML Kit On-Device
- Detección de texto en tiempo real
- Resaltado de links y texto seleccionable
- Detección de idioma automática (usando estadísticas de caracteres)

### 3. Translation Module
- **Motor local**: Usar modelos On-device o librerías de traducción
- Fallback a APIs del sistema disponibles
- Sin envío de datos a servidores terceros por defecto
- Interfaz de selector de idiomas en la capsula

### 4. Search Module
- **Búsqueda de texto**: Intentos de búsqueda web con proveedores configurables
- **Búsqueda de imágenes**: 
  - API choices: Yandex Images, Google Lens (a través de API no oficial o SDK)
  - Selección de área por toque/dibujo
  - Expansión de capsula con resultados

### 5. Configuration Layer
- SharedPreferences o Room DB para persistencia
- Configuración de:
  - Posición de capsula
  - Tiempo de presión requerida
  - Idiomas preferidos
  - Proveedores de búsqueda activos
  - Apariencia/theme

## Flujo de Interacción

### Flujo Normal (Activación)
1. Usuario presiona y mantiene pantalla > 1s (configurable)
2. SSS Overlay se activa
3. Sistema detecta texto en pantalla automaticamente
4. Capsula aparece en posición configurada
5. Capsula muestra: Texto detectado, botón Traducir, Botones Buscar/Copiar

### Flujo de Traducción
1. Usuario presiona botón "Traducir" en capsula
2. Capsula se reemplaza con selector de idiomas
3. Idioma original: "Auto-detected" o idioma seleccionado
4. Idioma a traducir: Idioma del sistema por defecto, configurable
5. Texto traducido reemplaza el contenido de la capsula
6. Opción de cambiar idiomas haciendo clic en la capsula

### Flujo de Búsqueda de Imágenes
1. Usuario presiona y mantiene para dibujar/encerar área
2. Capsula se contrae o cambia de modo
3. Área seleccionada se envía al proveedor de búsqueda elegido
4. Capsula se expande mostrando resultados
5. Barra de búsqueda y botón de proveedor visibles
6. Opción de cerrar y volver a seleccionar

### Flujo de Búsqueda de Texto
1. Usuario selecciona texto en pantalla
2. Capsula se expande con proveedores de búsqueda de texto
3. No aparece botón de traducir
4. Barra de búsqueda funcional para consultas web

## Almacenamiento Local
- Historial de búsquedas en archivo SQLite o Room DB
- Configuración en SharedPreferences
- Sin envío a servidores externos

## Consideraciones de Performance
- OCR y traducción deben ser on-device cuando sea posible
- Overlay debe ser ligero para no afectar rendimiento de juegos/videos
- Gestión de memoria para imágenes seleccionadas
- Optimización de detección de solo áreas visibles

## Material You Integration
- Colores dinámicos basados en el fondo de pantalla
- Theme adaptativo del sistema
- Ripple effects en botones
- Shapes y esquinas redondeadas consistentes