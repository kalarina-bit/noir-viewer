package com.noir.viewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noir.viewer.ui.components.GlassIconButton
import com.noir.viewer.ui.components.MonoImage
import com.noir.viewer.ui.components.PillButton
import com.noir.viewer.ui.theme.Noir

/** Экран-«онбординг» с подтверждением возраста. */
@Composable
fun GateScreen(onConfirm: () -> Unit, onExit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("NOIR", color = Noir.Paper, fontFamily = Noir.Condensed, fontSize = 22.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Noir.Paper, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) { Text("18+", color = Noir.Paper, fontSize = 12.sp) }
        }

        // Веер из трёх карточек
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            FanCard("gate-a", rotation = -12f, dx = -78)
            FanCard("gate-c", rotation = 12f, dx = 78)
            FanCard("gate-b", rotation = 0f, dx = 0)
            GlassIconButton(Icons.Filled.PlayArrow, null, {}, size = 56.dp)
        }

        Text(
            "ТОЛЬКО\nДЛЯ ВЗРОСЛЫХ",
            style = MaterialTheme.typography.displayLarge,
            color = Noir.Paper,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Приложение предназначено для материалов 18+. Подтвердите, что вам исполнилось 18 лет " +
                "и просмотр такого контента законен там, где вы находитесь.",
            color = Noir.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Выйти", onExit, Modifier.weight(1f), primary = false)
            PillButton("Мне есть 18", onConfirm, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FanCard(seed: String, rotation: Float, dx: Int) {
    MonoImage(
        url = null,
        seed = seed,
        modifier = Modifier
            .offset(x = dx.dp, y = if (rotation == 0f) 0.dp else 14.dp)
            .size(width = 150.dp, height = 224.dp)
            .graphicsLayer { rotationZ = rotation }
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
    )
}
