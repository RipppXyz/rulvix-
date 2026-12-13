package com.rulvix.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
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
    const val IntroDurationMs: Int = 2100
    const val MinHoldMs: Long = 2900L
    const val NonHomeHoldFloorMs: Long = 2300L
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

    val logoAlpha = remember { mutableFloatStateOf(1f) }
    val logoScale = remember { mutableFloatStateOf(1f) }
    val paintProgress = remember { mutableFloatStateOf(0f) }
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
                // Paint the wordmark stroke by stroke with a soft ease-in-out.
                paintProgress.floatValue = if (f < 0.5f) 2f * f * f else 1f - ((-2f * f + 2f) * (-2f * f + 2f)) / 2f
                f >= 1f
            }
            if (done) break
        }
        paintProgress.floatValue = 1f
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
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val sc = logoScale.floatValue
                    scaleX = sc
                    scaleY = sc
                    alpha = logoAlpha.floatValue
                }
        ) {
            drawRulvixWordmark(paintProgress.floatValue)
        }
    }
}

private fun p(x: Float, y: Float) = Offset(x, y)

private class WordmarkGlyph(val color: Color, val width: Float, val strokes: List<List<Offset>>)

/** R U L V I X, each letter in its own accent colour, drawn as thick round-capped strokes. */
private val WordmarkGlyphs = listOf(
    WordmarkGlyph(
        Color(0xFFE50914), 0.9f,
        listOf(
            listOf(p(0f, 1f), p(0f, 0f), p(0.62f, 0f), p(0.9f, 0.12f), p(0.9f, 0.36f), p(0.62f, 0.5f), p(0f, 0.5f)),
            listOf(p(0.4f, 0.5f), p(0.95f, 1f))
        )
    ),
    WordmarkGlyph(
        Color(0xFF38BDF8), 0.9f,
        listOf(listOf(p(0f, 0f), p(0f, 0.7f), p(0.12f, 0.93f), p(0.45f, 1f), p(0.78f, 0.93f), p(0.9f, 0.7f), p(0.9f, 0f)))
    ),
    WordmarkGlyph(
        Color(0xFF3DDC4B), 0.8f,
        listOf(listOf(p(0f, 0f), p(0f, 1f), p(0.8f, 1f)))
    ),
    WordmarkGlyph(
        Color(0xFF2F6BFF), 1f,
        listOf(listOf(p(0f, 0f), p(0.5f, 1f), p(1f, 0f)))
    ),
    WordmarkGlyph(
        Color(0xFFF5B301), 0.1f,
        listOf(listOf(p(0.05f, 0f), p(0.05f, 1f)))
    ),
    WordmarkGlyph(
        Color(0xFF9B5CFF), 1f,
        listOf(listOf(p(0f, 0f), p(1f, 1f)), listOf(p(1f, 0f), p(0f, 1f)))
    ),
)

private fun DrawScope.drawRulvixWordmark(progress: Float) {
    val gap = 0.38f
    val totalUnits = WordmarkGlyphs.sumOf { it.width.toDouble() }.toFloat() + gap * (WordmarkGlyphs.size - 1)
    val u = size.width * 0.82f / totalUnits
    val h = u * 1.55f
    val left = (size.width - totalUnits * u) / 2f
    val top = (size.height - h) / 2f
    val stroke = u * 0.2f

    // Total painted length across all strokes so speed is uniform between letters.
    var total = 0f
    var xOff = 0f
    for (g in WordmarkGlyphs) {
        for (st in g.strokes) {
            for (i in 0 until st.size - 1) {
                total += kotlin.math.hypot((st[i + 1].x - st[i].x) * g.width * u, (st[i + 1].y - st[i].y) * h)
            }
        }
    }
    var budget = progress.coerceIn(0f, 1f) * total
    var tip: Offset? = null
    var tipColor = Color.White
    xOff = 0f
    loop@ for (g in WordmarkGlyphs) {
        for (st in g.strokes) {
            for (i in 0 until st.size - 1) {
                val a = Offset(left + (xOff + st[i].x * g.width) * u, top + st[i].y * h)
                val b = Offset(left + (xOff + st[i + 1].x * g.width) * u, top + st[i + 1].y * h)
                val len = kotlin.math.hypot(b.x - a.x, b.y - a.y)
                if (budget <= 0f) break@loop
                val f = if (len <= 0f) 1f else (budget / len).coerceAtMost(1f)
                val end = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
                drawLine(g.color, a, end, strokeWidth = stroke, cap = StrokeCap.Round)
                tip = end
                tipColor = g.color
                budget -= len
                if (f < 1f) break@loop
            }
        }
        xOff += g.width + gap
    }
    // Brush tip while painting.
    if (progress in 0.001f..0.999f) {
        tip?.let {
            drawCircle(Color.White.copy(alpha = 0.9f), radius = stroke * 0.38f, center = it)
            drawCircle(tipColor.copy(alpha = 0.25f), radius = stroke * 0.9f, center = it)
        }
    }
}
