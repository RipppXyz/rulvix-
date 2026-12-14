package com.rulvix.ui.auth

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

/**
 * Netflix-style poster wall: a grid of poster cells where every cell cross-fades to a new poster
 * on its own staggered timer, so the wall keeps changing smoothly instead of showing one poster.
 */
@Composable
fun RotatingPosterWall(
    posterUrls: List<String>,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    rows: Int = 2,
    intervalMs: Long = 3400L,
    fadeMs: Int = 1100,
) {
    val urls = remember(posterUrls) { posterUrls.filter { it.isNotBlank() }.distinct() }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (c in 0 until columns) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (r in 0 until rows) {
                    val cellIndex = c * rows + r
                    PosterCell(
                        urls = urls,
                        cellIndex = cellIndex,
                        cellCount = columns * rows,
                        intervalMs = intervalMs,
                        fadeMs = fadeMs,
                        modifier = Modifier.padding(top = if (c % 2 == 1) 18.dp else 0.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterCell(
    urls: List<String>,
    cellIndex: Int,
    cellCount: Int,
    intervalMs: Long,
    fadeMs: Int,
    modifier: Modifier = Modifier,
) {
    var step by remember(urls) { mutableIntStateOf(0) }
    LaunchedEffect(urls) {
        if (urls.size > 1) {
            delay(450L * cellIndex)
            while (true) {
                delay(intervalMs)
                step += 1
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A1A1A)),
    ) {
        if (urls.isNotEmpty()) {
            val shown = (cellIndex + step * cellCount) % urls.size
            Crossfade(
                targetState = shown,
                animationSpec = tween(fadeMs),
                label = "posterCell",
            ) { index ->
                AsyncImage(
                    model = urls[index],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
