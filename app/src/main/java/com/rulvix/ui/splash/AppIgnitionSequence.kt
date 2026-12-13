package com.rulvix.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rulvix.R
import com.rulvix.ui.theme.EuthopiarColors
import com.rulvix.ui.theme.LocalAmoledMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Timing tokens for the Rulvix- launch animation (logo fades in, then zooms into the screen center).
 * HomeRevealInitialScale and OpticalHoldSafetyCeilingMs are also read by HomeScreen / MainActivity.
 */
object AppIgnitionTokens {
    const val IntroDurationMs: Int = 2600
    const val MinHoldMs: Long = 3000L
    const val NonHomeHoldFloorMs: Long = 2600L
    const val OpticalHoldSafetyCeilingMs: Long = 8000L
    const val ZoomDurationMs: Int = 1300
    const val TouchUnlockMs: Long = 900L
    const val HeaderRevealMs: Long = 500L
    const val NonHomeExitDurationMs: Int = 450
    const val ReduceMotionHoldMs: Long = 320L
    const val ReduceMotionFadeMs: Int = 160
    const val MaxZoomScale: Float = 18f
    const val HomeRevealInitialScale: Float = 0.962f

    val IntroEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    val ZoomEase = CubicBezierEasing(0.60f, 0.0f, 0.30f, 1f)
}

/**
 * Rulvix- launch: the R logo fades in at the center, holds until Home data is ready,
 * then zooms smoothly toward the center of the screen while the splash dissolves into the app.
 * Progress values are snapshot FloatStates read only inside graphicsLayer lambdas (no recomposition per frame).
 */
@Composable
fun AppIgnitionSequence(
    onIgnitionFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The launch animation intentionally ignores reduce-motion / animator-scale = 0 so it always plays.
    val reduceMotion = false
    val isAmoled = LocalAmoledMode.current
    val baseBg = if (isAmoled) EuthopiarColors.AmoledBackground else EuthopiarColors.Background

    val logoAlpha = remember { mutableFloatStateOf(0f) }
    val logoScale = remember { mutableFloatStateOf(1f) }
    val streakProgress = remember { mutableFloatStateOf(0f) }
    val streakFade = remember { mutableFloatStateOf(1f) }
    val curtainAlpha = remember { mutableFloatStateOf(1f) }
    var isTouchUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // 1. Intro: fade + gentle scale-up of the logo
        val introStartNs = System.nanoTime()
        val introMs = if (reduceMotion) AppIgnitionTokens.ReduceMotionFadeMs.toFloat()
        else AppIgnitionTokens.IntroDurationMs.toFloat()
        while (isActive) {
            val done = androidx.compose.runtime.withFrameNanos { frameNs ->
                val f = ((frameNs - introStartNs) / 1_000_000f / introMs).coerceIn(0f, 1f)
                // Wordmark is revealed left-to-right (0..0.5), then held with a slow glow drift.
                val reveal = (f / 0.5f).coerceIn(0f, 1f)
                streakProgress.floatValue = if (reveal < 0.5f) 2f * reveal * reveal else 1f - ((-2f * reveal + 2f) * (-2f * reveal + 2f)) / 2f
                logoAlpha.floatValue = 1f
                logoScale.floatValue = 1f + 0.05f * f
                f >= 1f
            }
            if (done) break
        }
        streakProgress.floatValue = 1f
        logoAlpha.floatValue = 1f
        logoScale.floatValue = 1f

        // 2. Hold until Home data (or onboarding / pin lock) is ready, with a safety ceiling
        withTimeoutOrNull(AppIgnitionTokens.OpticalHoldSafetyCeilingMs) {
            combine(
                AppLaunchCoordinator.isHomeDataReady,
                AppLaunchCoordinator.destinationMode
            ) { homeReady, mode ->
                homeReady || mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
            }.first { it }
        }
        val mode = AppLaunchCoordinator.destinationMode.value
        val isNonHome = mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
        val floorMs = when {
            reduceMotion -> AppIgnitionTokens.ReduceMotionHoldMs
            isNonHome -> AppIgnitionTokens.NonHomeHoldFloorMs
            else -> AppIgnitionTokens.MinHoldMs
        }
        val elapsedMs = (System.nanoTime() - introStartNs) / 1_000_000L
        if (elapsedMs < floorMs) delay(floorMs - elapsedMs)

        // 3. Exit
        if (reduceMotion || isNonHome) {
            AppLaunchCoordinator.updateHomeRevealProgress(1f)
            AppLaunchCoordinator.notifyHeaderRevealReady()
            isTouchUnlocked = true
            val dur = (if (reduceMotion) AppIgnitionTokens.ReduceMotionFadeMs
            else AppIgnitionTokens.NonHomeExitDurationMs).toFloat()
            val startNs = System.nanoTime()
            while (isActive) {
                val done = androidx.compose.runtime.withFrameNanos { frameNs ->
                    val f = ((frameNs - startNs) / 1_000_000f / dur).coerceIn(0f, 1f)
                    streakFade.floatValue = 1f - f
                    curtainAlpha.floatValue = 1f - f
                    f >= 1f
                }
                if (done) break
            }
        } else {
            val headerJob = launch {
                delay(AppIgnitionTokens.HeaderRevealMs)
                AppLaunchCoordinator.notifyHeaderRevealReady()
            }
            val touchJob = launch {
                delay(AppIgnitionTokens.TouchUnlockMs)
                isTouchUnlocked = true
            }
            val startNs = System.nanoTime()
            val dur = AppIgnitionTokens.ZoomDurationMs.toFloat()
            val maxScale = AppIgnitionTokens.MaxZoomScale
            while (isActive) {
                val done = androidx.compose.runtime.withFrameNanos { frameNs ->
                    val f = ((frameNs - startNs) / 1_000_000f / dur).coerceIn(0f, 1f)
                    val e = AppIgnitionTokens.ZoomEase.transform(f)
                    // exponential scale feels uniform in speed while zooming
                    logoScale.floatValue = Math.pow(maxScale.toDouble(), e.toDouble()).toFloat()
                    // logo dissolves in the second half; curtain follows slightly earlier
                    streakFade.floatValue = (1f - ((f - 0.35f) / 0.65f)).coerceIn(0f, 1f)
                    curtainAlpha.floatValue = (1f - (f / 0.8f)).coerceIn(0f, 1f)
                    AppLaunchCoordinator.updateHomeRevealProgress(e)
                    f >= 1f
                }
                if (done) break
            }
            AppLaunchCoordinator.updateHomeRevealProgress(1f)
            headerJob.cancel()
            touchJob.cancel()
        }

        logoAlpha.floatValue = 0f
        streakFade.floatValue = 0f
        curtainAlpha.floatValue = 0f
        AppLaunchCoordinator.notifyIgnitionFinished()
        onIgnitionFinished()
    }

    val blockInput = if (!isTouchUnlocked) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture { awaitPointerEvent() }
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(blockInput),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = curtainAlpha.floatValue }
                .background(baseBg)
        )
        // RULVIX wordmark: red, bold, revealed left-to-right like the reference launch animation.
        androidx.compose.material3.Text(
            text = "RULVIX",
            color = androidx.compose.ui.graphics.Color(0xFFE50914),
            fontSize = 58.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
            letterSpacing = 3.sp,
            maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = androidx.compose.ui.graphics.Color(0x99E50914),
                    blurRadius = 36f
                )
            ),
            modifier = Modifier
                .graphicsLayer {
                    val sc = logoScale.floatValue
                    scaleX = sc
                    scaleY = sc
                    alpha = streakFade.floatValue * logoAlpha.floatValue
                }
                .drawWithContent {
                    val w = size.width * streakProgress.floatValue
                    clipRect(left = 0f, top = -size.height, right = w, bottom = size.height * 2f) {
                        this@drawWithContent.drawContent()
                    }
                }
        )
    }
}

private val StreakColors = listOf(
    Color(0xFFE50914), // Netflix red
    Color(0xFF38BDF8), // sky blue
    Color(0xFF3DDC4B), // green
    Color(0xFF2F6BFF), // blue
    Color(0xFFF5B301), // amber
    Color(0xFF9B5CFF), // violet
)

/**
 * Netflix-style light streaks: thin vertical glowing lines start stacked in the centre and slide
 * sideways, opening a gap in the middle. [progress] runs 0..1.
 */
private fun DrawScope.drawLightStreaks(progress: Float) {
    if (progress <= 0f) return
    val cx = size.width / 2f
    val count = 30
    val spread = size.width * 0.62f
    for (i in 0 until count) {
        // Deterministic pseudo-random spread in -1..1, widest streaks travel the farthest.
        val r = ((i * 0.6180339f) % 1f) * 2f - 1f
        val w = (2f + ((i * 37) % 7)) * 1.6f
        val delay = ((i * 13) % 10) / 10f * 0.25f
        val local = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
        val x = cx + r * spread * local
        val a = (kotlin.math.sin(local * Math.PI.toFloat()).coerceIn(0f, 1f) * 0.9f + 0.1f * local)
        val color = StreakColors[i % StreakColors.size]
        val brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.25f to color.copy(alpha = a),
            0.75f to color.copy(alpha = a),
            1f to Color.Transparent
        )
        // soft glow
        drawRect(brush, topLeft = Offset(x - w * 2.2f, 0f), size = Size(w * 4.4f, size.height), alpha = 0.22f)
        drawRect(brush, topLeft = Offset(x - w / 2f, 0f), size = Size(w, size.height))
    }
}
