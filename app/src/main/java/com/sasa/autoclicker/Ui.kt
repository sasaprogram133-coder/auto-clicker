package com.sasa.autoclicker

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

fun Modifier.bounceClick(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
fun Txt(
    t: String,
    size: Int = 15,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalPal.current.text,
    modifier: Modifier = Modifier,
    spacing: Float = 0f
) {
    Text(
        t, color = color, fontSize = size.sp, fontWeight = weight, modifier = modifier,
        letterSpacing = spacing.sp, lineHeight = (size * 1.25f).sp
    )
}

@Composable
fun Gap(h: Int) {
    Spacer(Modifier.height(h.dp))
}

@Composable
fun Appear(i: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((i * Store.ms(70)).toLong())
        shown = true
    }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(Store.ms(500), easing = FastOutSlowInEasing), label = "appear")
    Box(modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 48f }) { content() }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(pal.surface)
            .border(1.dp, pal.border, RoundedCornerShape(26.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, filled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPal.current
    val bg by animateColorAsState(if (filled) pal.accent else pal.surface2, tween(Store.ms(250)), label = "btn")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .bounceClick(onClick)
            .padding(vertical = 17.dp),
        Arrangement.Center,
        Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) Color.White else pal.text)
            Spacer(Modifier.width(8.dp))
        }
        Txt(text, 16, FontWeight.Bold, if (filled) Color.White else pal.text)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(pal.surface2)
            .padding(4.dp)
    ) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            val bg by animateColorAsState(if (sel) pal.accent else Color.Transparent, tween(Store.ms(250)), label = "seg")
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .bounceClick { onSelect(i) }
                    .padding(vertical = 11.dp),
                Alignment.Center
            ) {
                Txt(o, 14, FontWeight.SemiBold, if (sel) Color.White else pal.sub)
            }
        }
    }
}

@Composable
fun Dropdown(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surface2)
                .bounceClick { open = true }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            Txt(options[selected.coerceIn(0, options.lastIndex)], 15, FontWeight.SemiBold)
            Icon(Icons.Rounded.ArrowDropDown, null, tint = pal.text)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(i); open = false })
            }
        }
    }
}

@Composable
fun NumField(value: Long, modifier: Modifier = Modifier, onChange: (Long) -> Unit) {
    val pal = LocalPal.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            val d = s.filter { ch -> ch.isDigit() }.take(9)
            text = d
            d.toLongOrNull()?.let { n -> onChange(n.coerceAtLeast(1L)) }
        },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = pal.accent,
            unfocusedBorderColor = pal.surface2,
            focusedContainerColor = pal.surface2,
            unfocusedContainerColor = pal.surface2,
            cursorColor = pal.accent
        )
    )
}

@Composable
fun DurationField(title: String, sub: String, value: Long, unit: Int, onChange: (Long, Int) -> Unit) {
    val pal = LocalPal.current
    Txt(title, 17, FontWeight.SemiBold)
    Txt(sub, 13, color = pal.sub)
    Gap(10)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        NumField(value, Modifier.weight(1f)) { v -> onChange(v, unit) }
        Dropdown(listOf("milliseconds", "seconds", "minutes"), unit, Modifier.weight(1f)) { u -> onChange(value, u) }
    }
}
