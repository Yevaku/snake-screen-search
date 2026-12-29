# Snake Screen Search (SSS) - Project Scope

## Vision
Una aplicación FOSS de código abierto para búsqueda de imagen, traducción en pantalla y selección de texto, como alternativa libre y privada a Circle to Search, sin telemetría ni recolección de datos obligatoria.

## Objetivos Principales
1. **Búsqueda de pantalla**: Seleccionar áreas de la pantalla para buscar imágenes o texto
2. **Traducción local**: Traducir texto detectado en la pantalla sin enviar datos a internet
3. **Selección de texto**: Copiar o buscar texto detectado en la pantalla
4. **Interfaz tipo flotante**: Menú radial/ capsula que aparece al presionar y mantener la pantalla

## Alcance INCLUIDO

### Funcionalidades Core
- **Overlay/Float**: Sistema de superposición que funciona sobre otras aplicaciones
- **Capsula flotante**: Interfaz tipo bolita en una de 4 posiciones (izquierda, derecha, arriba, abajo)
- **Detención prolongada**: Presionar y mantener para activar el menú SSS
- **Detección de texto**: Reconocimiento automático de todo texto en pantalla (localmente)
- **Resaltado de elementos**: Links en azul, texto seleccionado con resaltado diferente

### Capsula y Botones
- **Capsula configurable**: Posición seleccionable por el usuario
- **Botón traducir**: Traduce texto detectado de forma local
- **Selector de idiomas**: 
  - Idioma original detectado automáticamente
  - Idioma de destino (configurable, por defecto idioma del sistema)
  - Múltiples idiomas en pantalla con selección específica
- **Opciones expandibles**: Buscar, Copiar, Traducir

### Búsqueda de Imágenes
- **Proveedores integrables**: Google Lens, Yandex, Bing Images, etc.
- **Selección de área**: Dibujar/encerar con el dedo el área a buscar
- **Expansión de resultados**: Capsula se expande mostrando resultados del proveedor seleccionado
- **Barra de búsqueda**: Dentro de la capsula expandida
- **Botón de proveedor**: En el lado izquierdo de la barra

### Búsqueda de Texto
- **Proveedores de texto**: Búsqueda web, Wikipedia, etc.
- **Sin botón de traducir**: En el modo búsqueda de texto

### Secuencia de Startup
- Pantalla de bienvenida con logo SSS
- Botones: Seguir, Atrás, Skip (esquina superior derecha)
- Configuración de proveedores por defecto
- Ajustes de tiempo de presión para activar SSS
- Idiomas y configuraciones iniciales

### Configuración y Ajustes
- **Proveedores de búsqueda**: Añadir/quitar para texto e imágenes
- **Idiomas**: Gestionar idiomas de detección y traducción
- **Tiempo de activación**: Configurar cuánto tiempo presionar para abrir SSS
- **Apariencia**: Temas, colores, estilo de la capsula
- **General**: Información de la app, historial local de búsqueda
- **Información de la app**: Versión, licencia, créditos

### Características Técnicas FOSS
- **Sin telemetría**: Ningún dato se envía automáticamente
- **Sin recolección de datos**: Todo procesamiento es local
- **Código abierto**: Repositorio público en GitHub
- **Offline-first**: Funcionalidades básicas sin internet

## Excluido del Alcance (Fase 1)
- *Funcionalidades que requieren internet obligatorio* (solo para búsquedas explícitas)
- *Sincro entre dispositivos* (historial es local)
- *Modos múltiples de activation* (solo presión sostenida inicialmente)
- *Integración con asistentes de voz*
- *Modo retrato/vertical exclusivo*

## Limitaciones Conocidas
- Requiere acceso de accesibilidad/lectura de pantalla en Android
- El rendimiento de OCR depende del dispositivo
- La traducción local requiere motores TTS/ML disponibles en el dispositivo