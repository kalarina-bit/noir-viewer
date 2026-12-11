package com.noir.viewer.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.noir.viewer.data.Title
import com.noir.viewer.ui.theme.Noir
import java.util.Locale
import kotlin.random.Random

/* ---------- Монохром ---------- */

/** Фильтр, который делает любое изображение чёрно-белым. */
val Grayscale: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Изображение из сети в ч/б. Пока картинка грузится или если ссылки нет —
 * показывается генеративная монохромная заглушка.
 */
@Composable
fun MonoImage(
    url: String?,
    seed: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showArt: Boolean = true,
) {
    Box(modifier) {
        if (showArt) GenerativeArt(seed, Modifier.matchParentSize())
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = contentScale,
                colorFilter = Grayscale,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

private class ArtSpec(
    val top: Color,
    val bottom: Color,
    val blobs: List<FloatArray>,
    val rings: List<FloatArray>,
)

private fun artSpec(seed: String): ArtSpec {
    val r = Random(seed.hashCode())
    fun gray(min: Float, max: Float): Color {
        val v = min + r.nextFloat() * (max - min)
        return Color(v, v, v)
    }
    return ArtSpec(
        top = gray(0.18f, 0.34f),
        bottom = gray(0.04f, 0.09f),
        blobs = List(4) {
            floatArrayOf(r.nextFloat(), r.nextFloat(), 0.2f + r.nextFloat() * 0.5f, 0.06f + r.nextFloat() * 0.14f)
        },
        rings = List(2) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.2f + r.nextFloat() * 0.5f) },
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
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = b[3]), Color.Transparent),
                    center = c,
                    radius = rad,
                ),
                radius = rad,
                center = c,
            )
        }
        spec.rings.forEach { ring ->
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = ring[2] * size.minDimension,
                center = Offset(ring[0] * size.width, ring[1] * size.height),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

/* ---------- Кнопки и бейджи ---------- */

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    filled: Boolean = false,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) Noir.Paper else Noir.Scrim)
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (filled) Noir.Ink else Noir.Paper, modifier = Modifier.size(size * 0.48f))
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    icon: ImageVector? = null,
) {
    Row(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(if (primary) Noir.Paper else Noir.SurfaceHigh)
            .border(1.dp, if (primary) Noir.Paper else Noir.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (primary) Noir.Ink else Noir.Paper
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun RatingBadge(rating: Double, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Noir.Paper)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(String.format(Locale.US, "%.1f", rating), color = Noir.Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/* ---------- Навигация и вкладки ---------- */

data class NavItem(val route: String, val icon: ImageVector, val label: String)

/** Плавающий таб-бар-«таблетка»: активный пункт — светлый круг. */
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
            .background(Noir.SurfaceHigh.copy(alpha = 0.94f))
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
                    .background(if (active) Noir.Paper else Color.Transparent)
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon,
                    item.label,
                    tint = if (active) Noir.Ink else Noir.Muted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun ChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { option ->
            val active = option == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (active) Noir.Paper else Color.Transparent)
                    .border(1.dp, if (active) Noir.Paper else Noir.Line, RoundedCornerShape(50))
                    .clickable { onSelect(option) }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    option,
                    color = if (active) Noir.Ink else Noir.Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** Вкладки с надстрочными счётчиками: «Эпизоды¹² Галерея²⁵». */
@Composable
fun CountTabs(
    tabs: List<Pair<String, Int>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        tabs.forEachIndexed { i, (label, count) ->
            val active = i == selected
            Column(Modifier.clickable { onSelect(i) }) {
                Text(
                    buildAnnotatedString {
                        append(label)
                        withStyle(
                            SpanStyle(
                                fontSize = 9.sp,
                                baselineShift = BaselineShift.Superscript,
                                color = Noir.Muted,
                            )
                        ) { append(" $count") }
                    },
                    color = if (active) Noir.Paper else Noir.Dim,
                    fontSize = 16.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .height(2.dp)
                        .width(if (active) 22.dp else 0.dp)
                        .background(Noir.Paper)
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
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Noir.Paper, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                color = Noir.Muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(6.dp),
            )
        }
    }
}

/** Ряд «2021 / год · 8.7 / рейтинг · 2ч 35м / время». */
@Composable
fun StatRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        stats.forEach { (value, label) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = Noir.Paper, fontSize = 20.sp)
                Spacer(Modifier.height(4.dp))
                Text(label, color = Noir.Muted, fontSize = 12.sp)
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
                    .background(if (i == current) Noir.Paper else Noir.Dim)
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
    wide: Boolean = false,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        MonoImage(
            url = if (wide) title.backdrop ?: title.poster else title.poster,
            seed = title.id + if (wide) "-wide" else "",
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.85f),
                    )
                )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                title.title,
                color = Noir.Paper,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOf(title.year.takeIf { it > 0 }?.toString(), title.duration.ifBlank { null })
                        .filterNotNull()
                        .joinToString(" · "),
                    color = Noir.Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                if (title.rating > 0) RatingBadge(title.rating)
            }
        }
    }
}
