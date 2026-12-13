package com.rulvix.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Entry point of the Music tab. The SimpMusic engine is being merged in; until then this tab shows a
 * short notice instead of a half-working player.
 */
@Composable
fun MusicHomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Music", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(
            "Coming in the next update.",
            color = Color(0xFFB3B3B3),
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
