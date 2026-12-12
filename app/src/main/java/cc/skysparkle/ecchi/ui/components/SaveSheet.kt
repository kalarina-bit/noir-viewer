package cc.skysparkle.ecchi.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Playlist
import cc.skysparkle.ecchi.ui.theme.Ecchi

/**
 * Окно «Сохранить в»: избранное и все плейлисты одним списком с галочками.
 * Новый плейлист создаётся прямо здесь, и тайтл или эпизод сразу попадает в него.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSheet(
    heading: String,
    subtitle: String?,
    image: String?,
    imageSeed: String,
    isFavorite: Boolean,
    playlists: List<Playlist>,
    inPlaylist: (Playlist) -> Boolean,
    onToggleFavorite: () -> Unit,
    onTogglePlaylist: (Playlist, Boolean) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Ecchi.SurfaceHigh,
        contentColor = Ecchi.Paper,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RemoteImage(
                    image,
                    imageSeed,
                    Modifier
                        .size(width = 48.dp, height = 64.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.save_title), color = Ecchi.Muted, fontSize = 12.sp)
                    Text(
                        heading,
                        color = Ecchi.Paper,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) Text(subtitle, color = Ecchi.Muted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            SaveRow(
                icon = if (isFavorite) R.drawable.ri_heart_3_fill else R.drawable.ri_heart_3_line,
                iconTint = if (isFavorite) Ecchi.Accent else Ecchi.Paper,
                label = stringResource(R.string.nav_favorites),
                checked = isFavorite,
                onClick = onToggleFavorite,
            )
            HorizontalDivider(color = Ecchi.Line, modifier = Modifier.padding(vertical = 8.dp))
            Text(
                stringResource(R.string.section_playlists),
                color = Ecchi.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            if (playlists.isNotEmpty()) {
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        val checked = inPlaylist(playlist)
                        SaveRow(
                            icon = R.drawable.ri_play_list_add_line,
                            iconTint = Ecchi.Paper,
                            label = playlist.name,
                            checked = checked,
                            onClick = { onTogglePlaylist(playlist, !checked) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            NewPlaylistField(onCreate = onCreatePlaylist)
        }
    }
}

/** Строка списка: иконка, название и круглая галочка справа. */
@Composable
private fun SaveRow(
    @DrawableRes icon: Int,
    iconTint: Color,
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val circle by animateColorAsState(if (checked) Ecchi.Accent else Color.Transparent, tween(200), label = "saveCheck")
    val outline by animateColorAsState(if (checked) Ecchi.Accent else Ecchi.Dim, tween(200), label = "saveOutline")
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            color = Ecchi.Paper,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(circle)
                .border(1.5.dp, outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(painterResource(R.drawable.ri_check_line), null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Поле «Новый плейлист» с кнопкой создания. */
@Composable
private fun NewPlaylistField(onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val submit: () -> Unit = {
        if (name.isNotBlank()) {
            onCreate(name.trim())
            name = ""
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(Ecchi.Surface)
                .border(1.dp, Ecchi.Line, RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (name.isEmpty()) Text(stringResource(R.string.playlist_new), color = Ecchi.Dim, fontSize = 14.sp)
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(color = Ecchi.Paper, fontSize = 14.sp),
                cursorBrush = SolidColor(Ecchi.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        PillButton(
            stringResource(R.string.action_create),
            onClick = submit,
            icon = R.drawable.ri_add_line,
            height = 44.dp,
            enabled = name.isNotBlank(),
        )
    }
}
