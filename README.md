# Snake Screen Search (SSS)

**FOSS screen search, translation and text selection alternative to Circle to Search.**

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-21%2B-green.svg)](https://developer.android.com)
[![FOSS](https://badges.fossy.co/foSS.svg)](https://github.com/tvktvyk/foSS)

## Vision

Snake Screen Search es una alternativa completamente libre y privada a Circle to Search. No hay telemetría, no hay recolección de datos y el uso de internet es opcional (solo para búsquedas explícitas).

## Características Principales

- **Capsula flotante**: Menú configurable en 4 posiciones (izquierda, derecha, arriba, abajo)
- **Traducción local**: Traduce texto detectado sin enviar datos a internet
- **Búsqueda de imágenes**: Selecciona áreas con el dedo y busca con proveedores como Yandex, Google Lens
- **Búsqueda de texto**: Buscar texto seleccionado con proveedores web
- **Sin permisos obligatorios**: Internet solo cuando el usuario lo solicita

## Empezando

### Requisitos
- Android 5.0 (API 21) o superior
- Permiso de "Pantalla siempre visible" (para el overlay)
- Permiso de "Servicio de accesibilidad" (para detección de texto)

### Instalación

```bash
# Desde fuente
git clone https://github.com/usuario/snake-screen-search.git
cd snake-screen-search
./gradlew installDebug
```

### Primera Apertura
1. Al abrir la aplicación por primera vez, verás la pantalla de startup
2. Configura el tiempo de presión para activar SSS
3. Selecciona la posición de la capsula
4. Elige tus proveedores de búsqueda preferidos
5. ¡Listo! Mantén presionada la pantalla para activar SSS

## Roadmap

Consulta [PROJECT_ROADMAP.md](PROJECT_ROADMAP.md) para el plan de desarrollo detallado.

## Licencia

Este proyecto está licenciado bajo la Licencia MIT - ver el archivo [LICENSE](LICENSE) para detalles.

## Contacto

- Repositorio: [GitHub](https://github.com/usuario/snake-screen-search)
- Issues: [Bug reports](https://github.com/usuario/snake-screen-search/issues)