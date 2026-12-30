# Snake Screen Search (SSS) - Project Roadmap

> Estado actual: núcleo funcional completo (OCR local, selección por toque y lazo, traducción in-place, búsqueda de texto/imagen, historial, introducción y ajustes). Pendiente principal: traducción neuronal local, más idiomas OCR, selector de idiomas dentro de la cápsula y publicación.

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
- [ ] Detección de idioma del sistema
- [ ] Opciones de selector de idiomas en capsula (por ahora en Ajustes)
- [ ] Expansión de capsula con resultados (las búsquedas se abren en el navegador)
- [x] Proveedores de búsqueda de imágenes (DuckDuckGo, Yandex, Bing)
- [x] Selección de área con dedo para búsqueda de imágenes (lazo + recorte)

### Entregables
- [x] Capsula configurable en 4 posiciones
- [ ] Menú de selección de idiomas
- [ ] Expansión de capsula hacia arriba/abajo con resultados
- [x] Integración con al menos un proveedor de imágenes
- [x] Selección de área para búsqueda de imágenes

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
