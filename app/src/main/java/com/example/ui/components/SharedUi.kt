package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NunColors

@Composable
fun rememberGoldFoilBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "gold_foil")
    val shift by transition.animateFloat(
        initialValue = -220f,
        targetValue = 620f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gold_foil_shift"
    )
    return Brush.linearGradient(
        colors = listOf(
            Color(0xFF8F5B0C),
            Color(0xFFD49627),
            Color(0xFFF6CB67),
            Color(0xFFFFF7D6),
            Color(0xFFF4C24D),
            Color(0xFFB67614),
            Color(0xFFFFE58F),
            Color(0xFFFFF9E0),
            Color(0xFFC8871C)
        ),
        start = Offset(shift, 0f),
        end = Offset(shift + 380f, 120f)
    )
}

@Composable
fun GoldFoilText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center
) {
    val brush = rememberGoldFoilBrush()
    Text(
        text = text,
        style = style.copy(brush = brush),
        textAlign = textAlign,
        modifier = modifier
    )
}

@Composable
fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape: Shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                val scale = if (enabled && pressed) 0.98f else 1f
                scaleX = scale
                scaleY = scale
                translationY = if (enabled && pressed) 2f else 0f
                alpha = if (enabled) 1f else 0.48f
            }
            .shadow(elevation = if (enabled) 10.dp else 2.dp, shape = shape, ambientColor = NunColors.LapisInk, spotColor = NunColors.LapisInk)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF3C45D), Color(0xFFD49627))
                )
            )
            .drawBehind {
                drawLine(
                    color = Color(0xB8FFF6D6),
                    start = Offset(0f, 1f),
                    end = Offset(size.width, 1f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = Color(0x7385540C),
                    start = Offset(0f, size.height - 1.5f),
                    end = Offset(size.width, size.height - 1.5f),
                    strokeWidth = 3f
                )
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color(0x66FFF8DE)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides NunColors.LapisInk) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

@Composable
fun InkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape: Shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                val scale = if (pressed) 0.98f else 1f
                scaleX = scale
                scaleY = scale
                translationY = if (pressed) 1.5f else 0f
            }
            .shadow(elevation = 6.dp, shape = shape, ambientColor = NunColors.LapisInk, spotColor = NunColors.LapisInk)
            .clip(shape)
            .background(Color(0xE00D1B30))
            .border(1.dp, Color(0x7AD49B35), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color(0x44F3C45D)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides NunColors.ParchmentText) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

@Composable
fun FolioCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(24.dp, shape, ambientColor = Color(0x9E050B16), spotColor = Color(0x9E050B16))
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xF0102039), Color(0xF70B172A)),
                    start = Offset(0f, 0f),
                    end = Offset(200f, 600f)
                )
            )
            .border(1.dp, Color(0x75DAA53E), shape)
    ) {
        content()
        val pipModifier = Modifier
            .size(6.dp)
            .rotate(45f)
            .background(Color(0xBFD49B35))
        Box(modifier = Modifier.align(Alignment.TopStart).padding(10.dp).then(pipModifier))
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).then(pipModifier))
        Box(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).then(pipModifier))
        Box(modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).then(pipModifier))
    }
}

fun formatNumber(value: Int): String = String.format("%,d", value)
