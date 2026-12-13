package com.rulvix.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
    const val IntroDurationMs: Int = 1500
    const val MinHoldMs: Long = 2200L
    const val NonHomeHoldFloorMs: Long = 2000L
    const val OpticalHoldSafetyCeilingMs: Long = 8000L
    const val ZoomDurationMs: Int = 1500
    const val TouchUnlockMs: Long = 900L
    const val HeaderRevealMs: Long = 500L
    const val NonHomeExitDurationMs: Int = 450
    const val ReduceMotionHoldMs: Long = 320L
    const val ReduceMotionFadeMs: Int = 160
    const val MaxZoomScale: Float = 36f
    const val HomeRevealInitialScale: Float = 0.962f

    // Centre of the counter (hole) of the R inside reu_logo.png, as a fraction of the image.
    const val HoleX: Float = 0.5253f
    const val HoleY: Float = 0.3161f
    const val LogoHeightDp: Int = 230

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
    val holeShift = remember { mutableFloatStateOf(0f) }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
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
                val e = AppIgnitionTokens.IntroEase.transform((f / 0.55f).coerceIn(0f, 1f))
                logoAlpha.floatValue = e
                logoScale.floatValue = 0.88f + 0.12f * e + 0.03f * f
                f >= 1f
            }
            if (done) break
        }
        logoAlpha.floatValue = 1f
        logoScale.floatValue = 1.03f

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
            playWhoosh(appContext)
            val startNs = System.nanoTime()
            val dur = AppIgnitionTokens.ZoomDurationMs.toFloat()
            val maxScale = AppIgnitionTokens.MaxZoomScale
            while (isActive) {
                val done = androidx.compose.runtime.withFrameNanos { frameNs ->
                    val f = ((frameNs - startNs) / 1_000_000f / dur).coerceIn(0f, 1f)
                    val e = AppIgnitionTokens.ZoomEase.transform(f)
                    // exponential scale feels uniform in speed while zooming
                    logoScale.floatValue = 1.03f * Math.pow((maxScale / 1.03f).toDouble(), e.toDouble()).toFloat()
                    holeShift.floatValue = e
                    // dive through the hole: the app shows through the counter as the curtain clears
                    streakFade.floatValue = (1f - ((f - 0.78f) / 0.22f)).coerceIn(0f, 1f)
                    curtainAlpha.floatValue = (1f - ((f - 0.25f) / 0.6f)).coerceIn(0f, 1f)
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
        // The R logo; the zoom dives into the counter (hole) of the R.
        Image(
            painter = painterResource(R.drawable.reu_logo),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .height(AppIgnitionTokens.LogoHeightDp.dp)
                .graphicsLayer {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        AppIgnitionTokens.HoleX, AppIgnitionTokens.HoleY
                    )
                    val sc = logoScale.floatValue
                    scaleX = sc
                    scaleY = sc
                    // slide the hole to the exact screen centre while zooming
                    val k = holeShift.floatValue
                    translationX = (0.5f - AppIgnitionTokens.HoleX) * size.width * k
                    translationY = (0.5f - AppIgnitionTokens.HoleY) * size.height * k
                    alpha = streakFade.floatValue * logoAlpha.floatValue
                }
        )
    }
}

/** Plays the short wind "whoosh" that accompanies the zoom. Best effort: never throws. */
private fun playWhoosh(context: android.content.Context) {
    try {
        val mp = android.media.MediaPlayer.create(context, R.raw.rulvix_whoosh) ?: return
        mp.setOnCompletionListener { it.release() }
        mp.setOnErrorListener { player, _, _ -> player.release(); true }
        mp.start()
    } catch (_: Throwable) {
    }
}
