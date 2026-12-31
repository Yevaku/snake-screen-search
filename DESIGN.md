# DESIGN.md — Snake Screen Search (Material 3 Expressive)

## 1. Estado actual y versión de Material 3
- **Capturas actuales**: [main_settings_top.png](docs/shots/main_settings_top.png), [main_settings_bottom.png](docs/shots/main_settings_bottom.png), [snapshot_overlay.png](docs/shots/snapshot_overlay.png), [snapshot_selection.png](docs/shots/snapshot_selection.png).
- **Referencias ausentes**: `docs/design-refs/` está vacío y `~/referencias/androidify` no existe en este entorno; el diseño se basa en `docs/ref/` y la app actual.
- **Auditoría**:
  - `MainActivity.kt` (`OnboardingScreen`, `SettingsScreen`): M3 estándar (`Button`, `Card`, `Switch`, `SingleChoiceSegmentedButtonRow`, `Slider`, `FilterChip`). Sin animaciones entre pasos ni `statusBarsPadding()` (en `main_settings_bottom.png` el título «Idiomas» se solapa con el reloj).
  - `CapsuleOverlay.kt` (`CapsuleBubble`): `Surface` circular con `CircularProgressIndicator` lineal al mantener pulsado (`CapsuleOverlay.kt:92`), sin rebote elástico.
  - `SnapshotOverlay.kt`: `Canvas` estático, `CornerButton` y `BaseSearchCapsule` sin transición de entrada/salida, `FloatingToolbar` casera (`SnapshotOverlay.kt:480`) y `CircularProgressIndicator` en OCR (`SnapshotOverlay.kt:566`).
- **Dependencias (`app/build.gradle.kts:10-16,36-43`)**: `applicationId = "com.snakescreensearch"`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`, `compose-bom:2024.10.01` (M3 1.3.x).
- **Actualización necesaria**: **Sí**, alinear el `compose-bom` completo con `androidx.compose.material3:material3:1.5.0` (estable, `docs/ref/compose-material3-releases.md:523-527`) y migrar `Slider` a `SliderState` (`compose-material3-releases.md:539-555`). `LoadingIndicator`, `MaterialShapes` y `.toShape()` requieren `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` (`docs/ref/compose-material3-releases.md:632-641`).

## 2. Tema objetivo (`Theme.kt`)
- **Color**: Dinámico en Android 12+ (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` → `dynamicDarkColorScheme` / `dynamicLightColorScheme`, `Theme.kt:36-38`). Alternativa para API 26–30: `expressiveLightColorScheme()` (`docs/ref/MaterialExpressiveTheme.md:1193-1215`) en claro y `darkColorScheme()` en oscuro (`Theme.kt:40-41`). `OverlayService.kt:287` mantiene `darkTheme = true`.
- **Formas**: `Shapes` expresivas + `MaterialShapes` (`Pill`, `Cookie9Sided`, `SoftBurst`) convertidas con `.toShape()` (`docs/ref/compose-material3-releases.md:592-595`) para burbuja, barras y resaltados.
- **Tipografía**: `Typography` con `defaultFontFamily` (`docs/ref/compose-material3-releases.md:608`) y jerarquía marcada en títulos de sección.
- **Movimiento**: `MaterialExpressiveTheme(colorScheme = ..., motionScheme = MotionScheme.expressive(), shapes = ..., typography = ...)` (`docs/ref/MaterialExpressiveTheme.composable.md:16-24`, `docs/ref/MotionScheme.md:40-47`).

## 3. Reemplazo de componentes

| Actual (archivo:línea) | Reemplazo expresivo | Fuente verificada |
|---|---|---|
| `MaterialTheme` (`Theme.kt:44`) | `MaterialExpressiveTheme` + `MotionScheme.expressive()` | `docs/ref/MaterialExpressiveTheme.composable.md:16`, `MotionScheme.md:40` |
| `SingleChoiceSegmentedButtonRow` (`MainActivity.kt:475,516`) | `ButtonGroup` + `ToggleButton` con `Modifier.animateWidth()` | `docs/ref/compose-material3-releases.md:571-574` |
| `FilterChip` (`MainActivity.kt:543,564,583,604`) | `FilterChip` M3 1.5 (sobrecarga con *shape morphing* + `FilterChipDefaults`) | `docs/ref/compose-material3-releases.md:577-578,979` |
| `Card` secciones/historial (`MainActivity.kt:381,407,618`) | `SegmentedListItem` / `Card` con `shapes` expresivas | `docs/ref/compose-material3-releases.md:150,597` |
| `CircularProgressIndicator` OCR (`SnapshotOverlay.kt:566`) | `LoadingIndicator` (`@ExperimentalMaterial3ExpressiveApi`) | `docs/ref/LoadingIndicator.composable.md:17-24` |
| `CircularProgressIndicator` pulso (`CapsuleOverlay.kt:92`) | `LoadingIndicator(progress = { ... })` o `CircularWavyProgressIndicator` | `docs/ref/LoadingIndicator.composable.md:9`, `compose-material3-releases.md:210` |
| `FloatingToolbar` casera (`SnapshotOverlay.kt:480-516`) | `HorizontalFloatingToolbar` | `docs/ref/HorizontalFloatingToolbar.composable.md:16-30` |

*No aplican ahora*: `FloatingActionButtonMenu` (`MaterialExpressiveTheme.md:425`) ni `Carousel` (`compose-material3-releases.md:613`), al no haber FAB con submenú ni galería horizontal.

## 4. Especificación de movimiento

| Elemento | Animación | Disparador | Especificación | Estado |
|---|---|---|---|---|
| `OnboardingScreen` pasos | `AnimatedContent` deslizamiento + fade | Cambio de `step` (0–3) | `MaterialTheme.motionScheme.defaultSpatialSpec()` | Implementada (`MainActivity.kt:190-211`) |
| `ToggleButton` / `FilterChip` | Morphing de radio de esquina + ancho | `checked` / `selected` | `defaultSpatialSpec()` + `Modifier.animateWidth()` | Implementada (`MainActivity.kt:520-589,787-810`) |
| `CapsuleBubble` | Escala elástica (`1f → 0.9f → 1.06f → 1f`) | `onPress` / soltar o activar | `MaterialTheme.motionScheme.fastSpatialSpec()` | Implementada (`CapsuleOverlay.kt:48-100`) |
| `SnapshotOverlay` raíz | `AnimatedVisibility` (`fadeIn` + `scaleIn(0.94f)`) | Abrir / cerrar overlay | `defaultEffectsSpec()` + `defaultSpatialSpec()` | Implementada (`SnapshotOverlay.kt:152-167`) |
| `BaseSearchCapsule` | `slideIn` desde borde de `CapsulePosition` | Entrar / salir en captura | `defaultSpatialSpec()` | Implementada (`SnapshotOverlay.kt:378-404`) |
| `HorizontalFloatingToolbar` | `scaleIn(0.85f)` + `fadeIn` / inverso | Aparecer/cambiar `selection` o `imageSelection` | `fastSpatialSpec()` / `fastEffectsSpec()` | Implementada (`SnapshotOverlay.kt:320-366,465-483`) |
| `LoadingIndicator` (OCR) | Morphing entre `RoundedPolygon`s | `ocrRunning == true` | `LoadingIndicatorDefaults.IndeterminateIndicatorPolygons` | Implementada (`SnapshotOverlay.kt:515-530`) |

## 5. Criterios de aceptación por pantalla
- **OnboardingScreen**: Transición animada fluida entre los 4 pasos; botones con feedback de resorte; sin solapamiento con barra de estado (`safeDrawingPadding`).
- **SettingsScreen**: Cabecera y contenido respetan `statusBarsPadding()` (sin solapar el reloj); grupos de posición y proveedor en `ButtonGroup` con compresión animada al pulsar; chips con cambio de forma visible al seleccionar.
- **CapsuleBubble**: Al pulsar comprime con resorte; el progreso de pulsación larga (`holdTimeMs`) usa indicador expresivo; al soltar antes de tiempo rebota sin cortes.
- **SnapshotOverlay**: Entrada/salida animada del overlay y de `BaseSearchCapsule` según `CapsulePosition`; `LoadingIndicator` visible únicamente mientras `ocrRunning == true`; `HorizontalFloatingToolbar` aparece con `scaleIn`+`fadeIn` junto a la selección sin salirse de pantalla.

## 6. Verificación en el móvil (`R58T31BZZ6B`)
```bash
./gradlew installDebug
adb -s R58T31BZZ6B shell am start -n com.snakescreensearch/.MainActivity
adb -s R58T31BZZ6B exec-out screencap -p > "docs/shots/verify_settings_top.png"
adb -s R58T31BZZ6B shell input swipe 540 1600 540 500 300
adb -s R58T31BZZ6B exec-out screencap -p > "docs/shots/verify_settings_bottom.png"
# Long-press sobre la cápsula (coords 1080×2400; en otros móviles calcular vía `adb shell wm size` o `adb shell uiautomator dump`):
adb -s R58T31BZZ6B shell input swipe 540 2145 540 2145 900
adb -s R58T31BZZ6B exec-out screencap -p > "docs/shots/verify_snapshot.png"
adb -s R58T31BZZ6B shell input tap 300 1700
adb -s R58T31BZZ6B exec-out screencap -p > "docs/shots/verify_selection.png"
```

## 7. Accesibilidad y rendimiento
- **Reducir animaciones**: Leer `Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f`. Si es `0f`, usar `snap()` en `Animatable`/transiciones y sustituir `LoadingIndicator` continuo por icono/texto estático.
- **Rendimiento**: No ejecutar `infiniteTransition` en reposo; componer `LoadingIndicator` solo cuando `ocrRunning == true`; no animar el trazado del lazo en `Canvas` fuera de gestos activos.
- **TalkBack**: `HorizontalFloatingToolbar` mantiene la barra expandida automáticamente con exploración táctil activa (`docs/ref/HorizontalFloatingToolbar.composable.md:34`).

## 8. Qué NO cambiar
- Lógica de OCR (`OcrEngine.kt`), traducción (`LocalTranslator.kt`), búsqueda (`SearchProvider.kt`), servicio de accesibilidad (`SssAccessibilityService.kt`), persistencia (`SssPreferences.kt`), flujo/navegación (`MainScreen`) ni `PROJECT_ROADMAP.md`. En `OverlayService.kt` no cambiar la lógica de servicio, pero sí permitir diferir `removeView` (`OverlayService.kt:317,324`) hasta completar la animación de salida.

## 9. Orden de implementación
1. **Tramo 1 — Dependencias y tema**: Alinear `compose-bom` con `material3:1.5.0` en `app/build.gradle.kts`; migrar `SssTheme` (`Theme.kt`) a `MaterialExpressiveTheme` + `MotionScheme.expressive()` + `expressiveLightColorScheme()` (solo claro) + helper de movimiento reducido.
2. **Tramo 2 — Pantallas principales**: Añadir `Scaffold`/`safeDrawingPadding` en `MainActivity.kt`, `AnimatedContent` en `OnboardingScreen`, `SliderState` en `Slider` y `ButtonGroup`/`ToggleButton` + `SegmentedListItem` en `SettingsScreen`.
3. **Tramo 3 — Cápsula flotante**: Añadir resorte táctil e indicador expresivo en `CapsuleBubble` (`CapsuleOverlay.kt`).
4. **Tramo 4 — Modo captura**: Migrar `SnapshotOverlay.kt` a entrada/salida animada (difiriendo `removeView` en `OverlayService.kt`), `HorizontalFloatingToolbar` y `LoadingIndicator` en `BaseSearchCapsule`.

## 10. Registro
*(Vacío — completar un bloque por tramo, máx. 15 líneas en total)*
- Tramo 1 hecho | `app/build.gradle.kts`, `Theme.kt`, `MainActivity.kt:489-507` | `compose-bom:2025.12.00` + `material3:1.5.0-alpha10` (1.5.0 final exige AGP 9.1/SDK 37); `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `rememberReducedMotion()`, `SliderState` | Verificar: `installDebug` + `verify_tramo1.png` | Siguiente: Tramo 2.
- Tramo 2 hecho | `MainActivity.kt:190-790` | `safeDrawingPadding()`, `AnimatedContent` (`defaultSpatialSpec`) en `OnboardingScreen`, `ButtonGroup`+`overflowIndicator`+`customItem`+`ToggleButton`+`animateWidth`, `ExpressiveFilterChip` y `ListItem` segmentados en historial | Verificar: `verify_settings_top.png` / `verify_settings_bottom.png` | Siguiente: Tramo 3.
- Tramo 3 hecho | `CapsuleOverlay.kt:42-116` | Escala elástica (`1f→0.9f→1.06f→1f` con `fastSpatialSpec`) y `LoadingIndicator(progress = ...)` en `CapsuleBubble`, respetando `rememberReducedMotion()` | Verificar: `installDebug` + logcat sin errores | Siguiente: Tramo 4.
- Tramo 4 hecho | `SnapshotOverlay.kt:112-565` | `AnimatedVisibility` raíz (`fadeIn`+`scaleIn`), salida diferida antes de `onClose`/`onOpenSettings`, `HorizontalFloatingToolbar`, `slideIn` según `CapsulePosition`, `LoadingIndicator` en OCR; barras del sistema ocultas con `WindowInsetsController` (API 30+) | Verificar: `verify_snapshot.png` / `verify_selection.png` en `docs/shots/` | Siguiente: completado.

## 11. Top 5 cambios de mayor impacto
1. **Migrar a `material3:1.5.0` + `MaterialExpressiveTheme` con `MotionScheme.expressive()`**: habilita resortes y tokens expresivos globales en toda la app y overlays.
2. **Reemplazar `FloatingToolbar` casera por `HorizontalFloatingToolbar` con entrada/salida**: da vida a la barra de acciones sobre texto/imagen en `SnapshotOverlay`.
3. **Sustituir `CircularProgressIndicator` por `LoadingIndicator` en `BaseSearchCapsule` y `CapsuleBubble`**: hace visible el estado de OCR y la pulsación larga con morphing de formas.
4. **Migrar `SingleChoiceSegmentedButtonRow` a `ButtonGroup` + `ToggleButton` con `animateWidth()`**: aporta respuesta física y compresión expresiva en Ajustes.
5. **Añadir `AnimatedVisibility`/`AnimatedContent` + `safeDrawingPadding()` en `MainActivity` y `SnapshotOverlay`**: elimina cortes bruscos y corrige el solapamiento con la barra de estado.
