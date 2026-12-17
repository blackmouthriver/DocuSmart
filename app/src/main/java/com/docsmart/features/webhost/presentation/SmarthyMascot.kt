package com.docsmart.features.webhost.presentation

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

// Tiempos de la web (core/smarthy.ts y smarthy.ts), para que se sienta igual.
private const val GREET_AFTER_MS = 1400L
private const val WAVE_MS = 1500L
private const val CURIOUS_MS = 1100L
private const val BLINK_MIN_MS = 6000L
private const val BLINK_SPREAD_MS = 5000L
private const val FLOAT_HALF_CYCLE_MS = 1700
private const val POSE_FADE_MS = 160
private const val ENTRY_START_SCALE = 0.3f
private const val FLOAT_ROTATION_DEG = -1.5f
private val FLOAT_LIFT = 5.dp

/** Espera entre un guiño y el siguiente: entre 6 y 11 segundos (`random` va de 0 a 1). */
internal fun blinkDelayMs(random: Float): Long = BLINK_MIN_MS + (random.coerceIn(0f, 1f) * BLINK_SPREAD_MS).toLong()

/**
 * Imágenes de Smarthy: null mientras cargan; un mapa vacío si no se pudo leer la principal (el botón usa un
 * ícono de respaldo, y así no se ve ese ícono un instante antes de que aparezca Smarthy).
 */
@Composable
internal fun rememberMascotPoses(): Map<SmarthyPose, ImageBitmap>? {
    val context = LocalContext.current
    val poses by produceState<Map<SmarthyPose, ImageBitmap>?>(initialValue = null) {
        value =
            withContext(Dispatchers.IO) {
                val loaded =
                    SmarthyPose.entries
                        .mapNotNull { pose ->
                            runCatching {
                                context.assets.open(pose.asset).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                            }.getOrNull()?.let { pose to it }
                        }.toMap()
                loaded.takeIf { SmarthyPose.Idle in it } ?: emptyMap()
            }
    }
    return poses
}

/** Sin animaciones si la persona las apagó en el sistema (opciones de desarrollador o accesibilidad). */
@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/** Saluda al aparecer y de vez en cuando guiña un ojo, como en la web. */
@Composable
private fun rememberSmarthyPose(animate: Boolean): State<SmarthyPose> {
    val pose = remember { mutableStateOf(SmarthyPose.Idle) }
    LaunchedEffect(animate) {
        pose.value = SmarthyPose.Idle
        if (!animate) return@LaunchedEffect
        delay(GREET_AFTER_MS)
        pose.value = SmarthyPose.Wave
        delay(WAVE_MS)
        pose.value = SmarthyPose.Idle
        while (true) {
            delay(blinkDelayMs(Random.nextFloat()))
            pose.value = SmarthyPose.Curious
            delay(CURIOUS_MS)
            pose.value = SmarthyPose.Idle
        }
    }
    return pose
}

/**
 * Smarthy sin círculo: entra con un pequeño rebote, flota sobre una sombra suave (sube y baja con un leve
 * giro), saluda al aparecer y guiña de vez en cuando. Solo transforma la capa gráfica, sin recomponer.
 */
@Composable
internal fun SmarthyMascot(
    poses: Map<SmarthyPose, ImageBitmap>,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val pose by rememberSmarthyPose(animate)
    val entry = remember { Animatable(if (animate) ENTRY_START_SCALE else 1f) }
    LaunchedEffect(animate) {
        entry.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val lift =
        if (animate) {
            rememberInfiniteTransition(label = "smarthy-float")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(FLOAT_HALF_CYCLE_MS, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "lift",
                ).value
        } else {
            0f
        }
    Box(modifier = modifier) {
        MascotShadow(lift = lift, modifier = Modifier.align(Alignment.BottomCenter))
        Crossfade(
            targetState = pose,
            animationSpec = tween(POSE_FADE_MS),
            label = "smarthy-pose",
            modifier =
                Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationY = -FLOAT_LIFT.toPx() * lift
                    rotationZ = FLOAT_ROTATION_DEG * lift
                    scaleX = entry.value
                    scaleY = entry.value
                },
        ) { current ->
            Image(
                bitmap = poses[current] ?: poses.getValue(SmarthyPose.Idle),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Sombra elíptica bajo Smarthy; se estrecha y aclara cuando él sube. */
@Composable
private fun MascotShadow(
    lift: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(10.dp)) {
        val width = size.width * 0.48f * (1f - 0.2f * lift)
        val left = (size.width - width) / 2f
        drawOval(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1E1B4B).copy(alpha = 0.32f - 0.12f * lift), Color.Transparent),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = width / 2f,
                ),
            topLeft = Offset(left, 0f),
            size = Size(width, size.height),
        )
    }
}
