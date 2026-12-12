package cc.skysparkle.ecchi.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import cc.skysparkle.ecchi.R
import cc.skysparkle.ecchi.data.Title
import cc.skysparkle.ecchi.ui.theme.Ecchi
import java.util.Locale
import kotlin.random.Random

fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

fun formatRating(rating: Double): String = String.format(Locale.US, "%.1f", rating)

/** «12 тайтлов» с правильной формой числа для языка устройства. */
@Composable
fun titlesCount(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.titles_count, count, count)

/* ---------- Изображения ---------- */

/**
 * Картинка из сети. Пока грузится — ровный фон без лишней отрисовки;
 * если ссылки нет или загрузка упала — генеративная заглушка.
 */
@Composable
fun RemoteImage(
    url: String?,
    seed: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    var failed by remember(url) { mutableStateOf(false) }
    Box(modifier.background(Ecchi.Surface)) {
        if (url.isNullOrBlank() || failed) {
            GenerativeArt(seed, Modifier.matchParentSize())
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = contentScale,
                onError = { failed = true },
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

private class ArtSpec(val top: Color, val bottom: Color, val blobs: List<FloatArray>)

private fun artSpec(seed: String): ArtSpec {
    val r = Random(seed.hashCode())
    return ArtSpec(
        top = Ecchi.AccentDeep.copy(alpha = 0.35f + r.nextFloat() * 0.3f),
        bottom = Ecchi.Ink,
        blobs = List(3) {
            floatArrayOf(r.nextFloat(), r.nextFloat(), 0.25f + r.nextFloat() * 0.45f, 0.05f + r.nextFloat() * 0.1f)
        },
    )
}

@Composable
fun GenerativeArt(seed: String, modifier: Modifier = Modifier) {
    val spec = remember(seed) { artSpec(seed) }
    Canvas(modifier) {
        if (size.minDimension <= 1f) return@Canvas
        drawRect(Brush.verticalGradient(listOf(spec.top, spec.bottom)))
        spec.blobs.forEach { b ->
            val c = Offset(b[0] * size.width, b[1] * size.height)
            val rad = b[2] * size.minDimension
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White.copy(alpha = b[3]), Color.Transparent), c, rad),
                radius = rad,
                center = c,
            )
        }
    }
}

/** Логотип приложения с надписью. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, logoSize: Dp = 34.dp, showSubtitle: Boolean = true) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(logoSize))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "ECCHI",
                color = Ecchi.Paper,
                fontFamily = Ecchi.Condensed,
                fontSize = (logoSize.value * 0.78f).sp,
                letterSpacing = 2.sp,
                lineHeight = (logoSize.value * 0.8f).sp,
            )
            if (showSubtitle) {
                Text("エッチ", color = Ecchi.Accent, fontSize = 10.sp, letterSpacing = 3.sp)
            }
        }
    }
}

/* ---------- Кнопки и бейджи ---------- */

@Composable
fun GlassIconButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color = Ecchi.Paper,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Ecchi.Scrim)
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    @DrawableRes icon: Int? = null,
    height: Dp = 52.dp,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(height)
            .clip(shape)
            .background(
                when {
                    !enabled -> Ecchi.SurfaceHigh
                    primary -> Ecchi.Accent
                    else -> Ecchi.SurfaceHigh
                }
            )
            .border(1.dp, if (primary && enabled) Ecchi.Accent else Ecchi.Line, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (height < 44.dp) 14.dp else 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (enabled) Color.White else Ecchi.Muted
        if (icon != null) {
            Icon(painterResource(icon), null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            color = fg,
            fontSize = if (height < 44.dp) 13.sp else 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun RatingBadge(rating: Double, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Ecchi.Accent)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ri_star_fill), null, tint = Color.White, modifier = Modifier.size(9.dp))
        Spacer(Modifier.width(2.dp))
        Text(formatRating(rating), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(32.dp)
            .clip(shape)
            .background(if (selected) Ecchi.Paper else Ecchi.Surface)
            .border(1.dp, if (selected) Ecchi.Paper else Ecchi.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Ecchi.Ink else Ecchi.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Горизонтальный ряд чипов с отступами по краям экрана. */
@Composable
fun ChipRow(
    options: List<String>,
    selected: (String) -> Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
) {
    LazyRow(
        modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { option ->
            Chip(option, selected(option), { onSelect(option) })
        }
    }
}

/* ---------- Навигация ---------- */

data class NavItem(
    val route: String,
    @DrawableRes val icon: Int,
    @DrawableRes val activeIcon: Int,
    val label: String,
)

/** Плавающий таб-бар-«таблетка»: активный пункт — розовый круг. */
@Composable
fun PillNavBar(
    items: List<NavItem>,
    selected: String?,
    onSelect: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Ecchi.SurfaceHigh.copy(alpha = 0.96f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { item ->
            val active = item.route == selected
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (active) Ecchi.Accent else Color.Transparent)
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (active) item.activeIcon else item.icon),
                    item.label,
                    tint = if (active) Color.White else Ecchi.Muted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = Ecchi.Paper,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            Text(
                action,
                color = Ecchi.Accent,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(6.dp),
            )
        }
    }
}

/** Ряд «2021 / год · 8.7 / рейтинг · 4 / эпизоды». */
@Composable
fun StatRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        stats.forEach { (value, label) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = Ecchi.Paper, fontSize = 20.sp)
                Spacer(Modifier.height(4.dp))
                Text(label, color = Ecchi.Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun Dots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .height(4.dp)
                    .width(if (i == current) 14.dp else 4.dp)
                    .clip(CircleShape)
                    .background(if (i == current) Ecchi.Accent else Ecchi.Dim)
            )
        }
    }
}

/* ---------- Карточки ---------- */

@Composable
fun PosterCard(
    title: Title,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .clickable(onClick = onClick)
    ) {
        RemoteImage(title.poster, title.id, Modifier.matchParentSize())
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)))
        )
        if (title.rating > 0) {
            RatingBadge(title.rating, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 12.dp)
        ) {
            Text(
                title.title,
                color = Ecchi.Paper,
                fontSize = if (compact) 13.sp else 15.sp,
                lineHeight = if (compact) 16.sp else 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (title.year > 0) {
                Text(title.year.toString(), color = Ecchi.Muted, fontSize = if (compact) 10.sp else 11.sp)
            }
        }
    }
}

/** Горизонтальная полка постеров — одна на все разделы главной и плеера. */
@Composable
fun PosterShelf(
    titles: List<Title>,
    onOpen: (Title) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(titles, key = { it.id }) { t ->
            PosterCard(t, onClick = { onOpen(t) }, modifier = Modifier.size(width = 124.dp, height = 180.dp), compact = true)
        }
    }
}
