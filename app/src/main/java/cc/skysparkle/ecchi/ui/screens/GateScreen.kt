package cc.skysparkle.ecchi.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.ui.components.BrandMark
import cc.skysparkle.ecchi.ui.components.PillButton
import cc.skysparkle.ecchi.ui.theme.Ecchi

/** Первый экран: лого и подтверждение возраста. */
@Composable
fun GateScreen(onConfirm: () -> Unit, onExit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Ecchi.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.weight(1f), logoSize = 28.dp, showSubtitle = false)
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Ecchi.Accent, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) { Text("18+", color = Ecchi.Accent, fontSize = 12.sp) }
        }

        // Лого на мягком розовом свечении.
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(300.dp)
                    .background(Brush.radialGradient(listOf(Ecchi.Accent.copy(alpha = 0.28f), Ecchi.Ink.copy(alpha = 0f))))
            )
            Image(painterResource(R.drawable.logo), null, Modifier.size(210.dp))
        }

        Text(
            stringResource(R.string.gate_title),
            style = MaterialTheme.typography.displayLarge,
            color = Ecchi.Paper,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.gate_text),
            color = Ecchi.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.gate_exit), onExit, Modifier.weight(1f), primary = false)
            PillButton(stringResource(R.string.gate_confirm), onConfirm, Modifier.weight(1f))
        }
    }
}
