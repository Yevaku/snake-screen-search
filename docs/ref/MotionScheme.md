> Documentation index: https://developer.android.com/reference/llms.txt

# MotionScheme

Artifact: [androidx.compose.material3:material3](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt) [View Source](https://cs.android.com/search?q=file:androidx/compose/material3/MotionScheme.kt+class:androidx.compose.material3.MotionScheme) Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0) Common/AllAndroid/JVM
- Cmn

  ```
  interface MotionScheme
  ```

*** ** * ** ***

A motion scheme provides all the `FiniteAnimationSpec`s for a `MaterialTheme`.

Motion schemes are designed to create a harmonious motion for components in the app.

There are two built-in schemes, a `standard` and an `expressive`, that can be used as-is or customized.

You can customize the motion scheme for all components in the `MaterialTheme`.

## Summary

| ### Public companion functions |
|---|---|---|
| `MotionScheme` | `expressive()` Returns an expressive Material motion scheme. | Cmn |
| `MotionScheme` | `standard()` Returns a standard Material motion scheme. | Cmn |

| ### Public functions |
|---|---|---|
| `FiniteAnimationSpec<T>` | `<T : Any?> defaultEffectsSpec()` A default effects motion `FiniteAnimationSpec`. | Cmn |
| `FiniteAnimationSpec<T>` | `<T : Any?> defaultSpatialSpec()` A default spatial motion `FiniteAnimationSpec`. | Cmn |
| `FiniteAnimationSpec<T>` | `<T : Any?> fastEffectsSpec()` A fast effects motion `FiniteAnimationSpec`. | Cmn |
| `FiniteAnimationSpec<T>` | `<T : Any?> fastSpatialSpec()` A fast spatial motion `FiniteAnimationSpec`. | Cmn |
| `FiniteAnimationSpec<T>` | `<T : Any?> slowEffectsSpec()` A slow effects motion `FiniteAnimationSpec`. | Cmn |
| `FiniteAnimationSpec<T>` | `<T : Any?> slowSpatialSpec()` A slow spatial motion `FiniteAnimationSpec`. | Cmn |

## Public companion functions

### expressive

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun expressive(): MotionScheme
```

Returns an expressive Material motion scheme.

The expressive scheme is Material's recommended motion scheme for prominent UI elements and hero interactions. It provides a visually engaging motion feel.

### standard

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun standard(): MotionScheme
```

Returns a standard Material motion scheme.

The standard scheme is Material's basic motion scheme for utilitarian UI elements and recurring interactions. It provides a linear motion feel.

## Public functions

### defaultEffectsSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> defaultEffectsSpec(): FiniteAnimationSpec<T>
```

A default effects motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that do not change the shape or bounds of the component. For example, color animation.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.

### defaultSpatialSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> defaultSpatialSpec(): FiniteAnimationSpec<T>
```

A default spatial motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that may change the shape or bounds of the component. For color or alpha animations use the `effects` equivalent which ensures a "non-spatial" motion.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.

### fastEffectsSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> fastEffectsSpec(): FiniteAnimationSpec<T>
```

A fast effects motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that do not change the shape or bounds of the component. For example, color animation.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.

### fastSpatialSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> fastSpatialSpec(): FiniteAnimationSpec<T>
```

A fast spatial motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that may change the shape or bounds of the component. For color or alpha animations use the `effects` equivalent which ensures a "non-spatial" motion.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.

### slowEffectsSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> slowEffectsSpec(): FiniteAnimationSpec<T>
```

A slow effects motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that do not change the shape or bounds of the component. For example, color animation.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.

### slowSpatialSpec

Cmn Added in [1.5.0](https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt#1.5.0)

```
fun <T : Any?> slowSpatialSpec(): FiniteAnimationSpec<T>
```

A slow spatial motion `FiniteAnimationSpec`.

This motion spec is designed to be applied to animations that may change the shape or bounds of the component. For color or alpha animations use the `effects` equivalent which ensures a "non-spatial" motion.

`T` is the generic data type that will be animated by the system, as long as the appropriate `TwoWayConverter` for converting the data to and from an `AnimationVector` is supplied.