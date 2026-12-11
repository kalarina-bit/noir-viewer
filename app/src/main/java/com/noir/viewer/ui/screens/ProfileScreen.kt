package com.noir.viewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noir.viewer.ui.UiState
import com.noir.viewer.ui.components.PillButton
import com.noir.viewer.ui.components.StatRow
import com.noir.viewer.ui.theme.Noir

@Composable
fun ProfileScreen(
    state: UiState,
    onApplySource: (String) -> Unit,
    onClearFavorites: () -> Unit,
    onResetGate: () -> Unit,
) {
    var url by rememberSaveable(state.sourceUrl) { mutableStateOf(state.sourceUrl) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Noir.Ink)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 128.dp)
    ) {
        ScreenTitle("ПРОФИЛЬ")

        Card {
            StatRow(
                listOf(
                    state.titles.size.toString() to "тайтлов",
                    state.titles.sumOf { it.episodes.size }.toString() to "эпизодов",
                    state.favorites.size.toString() to "в избранном",
                )
            )
        }

        Spacer(Modifier.height(24.dp))
        Label("ИСТОЧНИК КАТАЛОГА")
        Text("Сейчас: ${state.sourceName}", color = Noir.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            singleLine = true,
            placeholder = { Text("https://example.com/catalog.json", color = Noir.Dim) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Noir.Paper,
                unfocusedBorderColor = Noir.Line,
                cursorColor = Noir.Paper,
                focusedTextColor = Noir.Paper,
                unfocusedTextColor = Noir.Paper,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Применить", { onApplySource(url) }, Modifier.weight(1f))
            PillButton("Локальный", { url = ""; onApplySource("") }, Modifier.weight(1f), primary = false)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Пустое поле — каталог из assets/catalog.json. Ссылка должна вести на JSON того же формата " +
                "(см. README). Подключайте только источники, на использование которых у вас есть права.",
            color = Noir.Dim,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

        Spacer(Modifier.height(28.dp))
        Label("ДАННЫЕ")
        PillButton("Очистить избранное", onClearFavorites, Modifier.fillMaxWidth(), primary = false)
        Spacer(Modifier.height(10.dp))
        PillButton("Сбросить подтверждение 18+", onResetGate, Modifier.fillMaxWidth(), primary = false)
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        color = Noir.Paper,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Noir.Surface)
            .border(1.dp, Noir.Line, RoundedCornerShape(24.dp))
            .padding(vertical = 20.dp)
    ) { content() }
}
