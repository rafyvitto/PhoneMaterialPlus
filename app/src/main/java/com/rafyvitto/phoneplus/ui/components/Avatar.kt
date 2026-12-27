package com.rafyvitto.phoneplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons

/**
 * Contact avatar: the contact photo when available, otherwise the initial on a tonal container
 * clipped to a stable per-contact M3 Expressive polygon (cookie, clover, sunny, gem...).
 */
@Composable
fun ContactAvatar(
    name: String?,
    photoUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape? = null,
    grayscale: Boolean = false,
) {
    val seed = name ?: "?"
    val resolvedShape = shape ?: remember(seed) { M3ExpressivePolygons.forKey(seed) }
    val cs = MaterialTheme.colorScheme
    val (container, content) = remember(seed, cs) {
        when ((seed.hashCode() and 0x7fffffff) % 3) {
            0 -> cs.primaryContainer to cs.onPrimaryContainer
            1 -> cs.secondaryContainer to cs.onSecondaryContainer
            else -> cs.tertiaryContainer to cs.onTertiaryContainer
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(resolvedShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        val fallback: @Composable () -> Unit = {
            Initials(name, content, size)
        }
        if (photoUri.isNullOrBlank()) {
            fallback()
        } else {
            SubcomposeAsyncImage(
                model = photoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (grayscale) GrayscaleFilter else null,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
                loading = { fallback() },
                error = { fallback() },
            )
        }
    }
}

@Composable
private fun Initials(name: String?, color: Color, size: Dp) {
    val initial = name?.firstOrNull { it.isLetter() }?.uppercaseChar()
    if (initial == null) {
        Icon(Icons.Filled.Person, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    } else {
        Text(
            text = initial.toString(),
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

val GrayscaleFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
