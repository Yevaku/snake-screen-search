# Snake Screen Search (SSS) - GitHub Repository Setup

## Repositorio Inicial
- **Nombre**: `snake-screen-search` o `sss-android`
- **Descripción**: "FOSS screen search, translation and text selection alternative to Circle to Search. Private, no telemetry, offline-first."
- **Licencia**: MIT License (recomendado para proyectos Android personales) o Apache 2.0
- **Visibilidad**: Pública

## Estructura de Carpetas Recomendada
```
/ Snake-Screen-Search/
  ├── .github/
  │   └── workflows/
  │       ├── build-and-test.yml
  │       └── release.yml
  ├── app/
  │   ├── src/main/
  │   ├── src/androidTest/
  │   └── src/test/
  ├── gradle/
  ├── locale/
  ├── documentation/
  └── README.md
```

## Archivos Obligatorios en Raíz
1. **README.md** - Descripción del proyecto, capturas, instalación
2. **LICENSE** - Archivo de licencia elegido
3. **CODE_OF_CONDUCT.md** - Conducta del proyecto (opcional pero recomendado)
4. **CONTRIBUTING.md** - Guía para contribuyentes
5. **gitignore** - Para Android (generado por Android Studio)

## Gitignore para Android
Archivo estándar generado por Android Studio que incluye:
- `/local.properties`
- `/*.iml`
- `/build/
- `.idea/`
- `/*.kpt/`

## Primera Configuración en GitHub

```bash
# Inicializar git
git init

# Añadir todos los archivos
git add .

# Primer commit
git commit -m "feat: initial SSS project structure

- Project scope and roadmap
- Technical specifications
- Basic overlay structure
- UI foundation with Jetpack Compose"

# Agregar repositorio remoto
git remote add origin git@github.com:usuario/snake-screen-search.git

# Push inicial
git push -u origin main
```

## Etiquetas de Release Recomendadas
- `v0.1.0` - Fase 1: Fundamentos (overlay, capsula básica, detección de texto)
- `v0.2.0` - Fase 2: Funcionalidades core (posiciones, traductor, búsqueda imágenes)
- `v0.3.0` - Fase 3: Búsqueda de texto y refinamiento
- `v0.4.0` - Fase 4: Configuración y avanzado
- `v1.0.0` - Fase 5: Estabilización y publicación

## Guidelines para Contribuciones
1. Fork del repositorio
2. Branch feature: `git checkout -b feature/nombre-caracteristica`
3. Commit descriptivos
4. Pull Request con descripción de cambios
5. Seguir código style del proyecto
6. Tests unitarios cuando sea posible

## Problemas Conocidos (Issue Templates)
Crear templates en `.github/ISSUE_TEMPLATE/`:
- `bug_report.md` - Reportar bugs
- `feature_request.md` - Solicitar nuevas funcionalidades
- `translation.md` - Para traducciones o idiomas
- `documentation.md` - Mejoras de documentación

## Continuous Integration
Sugerencias de workflows:
- **Build APK**: Compilar en cada push
- **Test**: Ejecutar tests unitarios disponibles
- **Code Quality**: Lint checks para Android
- **Release**: Auto-release en tags versionados