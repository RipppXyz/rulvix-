package com.rulvix.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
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
    const val IntroDurationMs: Int = 900
    const val MinHoldMs: Long = 1700L
    const val NonHomeHoldFloorMs: Long = 1200L
    const val OpticalHoldSafetyCeilingMs: Long = 8000L
    const val ZoomDurationMs: Int = 1400
    const val TouchUnlockMs: Long = 900L
    const val HeaderRevealMs: Long = 500L
    const val NonHomeExitDurationMs: Int = 450
    const val ReduceMotionHoldMs: Long = 320L
    const val ReduceMotionFadeMs: Int = 160
    const val MaxZoomScale: Float = 40f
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
    val logoScale = remember { mutableFloatStateOf(0.78f) }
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
                val e = AppIgnitionTokens.IntroEase.transform(f)
                logoAlpha.floatValue = e
                if (!reduceMotion) logoScale.floatValue = 0.78f + 0.22f * e
                f >= 1f
            }
            if (done) break
        }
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
                    logoAlpha.floatValue = 1f - f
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
                    logoAlpha.floatValue = (1f - ((f - 0.45f) / 0.55f)).coerceIn(0f, 1f)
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
        Image(
            painter = painterResource(id = R.drawable.reu_logo),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    val s = logoScale.floatValue
                    scaleX = s
                    scaleY = s
                    alpha = logoAlpha.floatValue
                }
        )
    }
}
