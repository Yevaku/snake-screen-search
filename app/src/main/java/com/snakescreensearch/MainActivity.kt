package com.snakescreensearch

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.ui.theme.SssTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SssTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen() {
    val context = LocalContext.current
    val prefs = remember { SssPreferences(context) }

    var overlayEnabled by remember { mutableStateOf(prefs.overlayEnabled) }
    var position by remember { mutableStateOf(prefs.capsulePosition) }
    var holdTimeMs by remember { mutableIntStateOf(prefs.holdTimeMs) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    // Refresca el estado del permiso al volver desde la pantalla de ajustes del sistema.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* la notificación del servicio es opcional */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Snake Screen Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Fase 1 · overlay y cápsula flotante",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Permiso de superposición
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Permiso de superposición", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (hasOverlayPermission) {
                        "Concedido: SSS puede dibujar la cápsula sobre otras apps."
                    } else {
                        "SSS necesita dibujar sobre otras apps para mostrar la cápsula."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!hasOverlayPermission) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    ) {
                        Text("Conceder permiso")
                    }
                }
            }
        }

        // Activar / desactivar overlay
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Activar SSS", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Mantén pulsada la cápsula durante $holdTimeMs ms para abrirla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = overlayEnabled && hasOverlayPermission,
                enabled = hasOverlayPermission,
                onCheckedChange = { checked ->
                    if (checked) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                        }
                        OverlayService.start(context)
                        prefs.overlayEnabled = true
                        overlayEnabled = true
                    } else {
                        OverlayService.stop(context)
                        prefs.overlayEnabled = false
                        overlayEnabled = false
                    }
                },
            )
        }

        // Posición de la cápsula
        Text("Posición de la cápsula", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CapsulePosition.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = position == option,
                    onClick = {
                        position = option
                        prefs.capsulePosition = option
                        if (overlayEnabled) OverlayService.refresh(context)
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = CapsulePosition.entries.size,
                    ),
                ) {
                    Text(option.label)
                }
            }
        }

        // Tiempo de pulsación
        Text(
            text = "Tiempo de pulsación: $holdTimeMs ms",
            style = MaterialTheme.typography.titleMedium,
        )
        Slider(
            value = holdTimeMs.toFloat(),
            onValueChange = { holdTimeMs = it.roundToInt() },
            onValueChangeFinished = {
                val snapped = (holdTimeMs / 50) * 50
                holdTimeMs = snapped
                prefs.holdTimeMs = snapped
                if (overlayEnabled) OverlayService.refresh(context)
            },
            valueRange = SssPreferences.MIN_HOLD_TIME_MS.toFloat()..SssPreferences.MAX_HOLD_TIME_MS.toFloat(),
        )
        Text(
            text = "Suelta el deslizador para aplicar el cambio en la cápsula.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
