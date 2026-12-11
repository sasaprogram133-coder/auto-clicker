package com.sasa.autoclicker

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Header(kicker: String, title: String) {
    val pal = LocalPal.current
    Column {
        Txt(kicker, 13, FontWeight.Bold, pal.accent, spacing = 2f)
        Gap(4)
        Txt(title, 32, FontWeight.Bold)
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier) {
    val pal = LocalPal.current
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(pal.surface)
            .border(1.dp, pal.border, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Txt(value, 21, FontWeight.Bold)
        Gap(4)
        Txt(label, 12, color = pal.sub)
    }
}

@Composable
fun Orb(running: Boolean) {
    val pal = LocalPal.current
    val inf = rememberInfiniteTransition(label = "orb")
    val dur = if (running) Store.ms(700) else Store.ms(2200)
    val s by inf.animateFloat(
        0.92f, 1.07f,
        infiniteRepeatable(tween(dur, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbScale"
    )
    Box(Modifier.fillMaxWidth().height(220.dp), Alignment.Center) {
        Box(
            Modifier
                .size(210.dp)
                .graphicsLayer { scaleX = s; scaleY = s }
                .background(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.45f), Color.Transparent)), CircleShape)
        )
        Box(
            Modifier
                .size(124.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(pal.accent, pal.accent.copy(alpha = 0.45f)))),
            Alignment.Center
        ) {
            Icon(Icons.Rounded.TouchApp, null, tint = Color.White, modifier = Modifier.size(54.dp))
        }
    }
}

@Composable
fun ClickerScreen() {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val serviceOn by Session.serviceOn.collectAsState()
    val overlayOn by Session.overlayOn.collectAsState()
    val running by Session.running.collectAsState()
    val count by Session.actCount.collectAsState()
    val cycles by Session.cycles.collectAsState()
    var showSave by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Appear(0) { Header("CLICKER", "Ready for impact.") }
        Appear(1) { Orb(running) }
        Appear(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Points", "$count", Modifier.weight(1f))
                Stat("Cycles", "$cycles", Modifier.weight(1f))
                Stat("Status", if (running) "Running" else "Idle", Modifier.weight(1f))
            }
        }
        Appear(3) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(10.dp).clip(CircleShape)
                            .background(if (serviceOn) Color(0xFF34C759) else Color(0xFFFF9500))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(if (serviceOn) "Accessibility service active" else "Accessibility service is off", 16, FontWeight.Bold)
                        Gap(3)
                        Txt(
                            if (serviceOn) "The floating panel can send taps and swipes."
                            else "Turn on Lumina Clicker in Accessibility settings, then come back.",
                            13, color = pal.sub
                        )
                    }
                }
            }
        }
        Appear(4) {
            PrimaryButton(
                text = when {
                    !serviceOn -> "Open accessibility settings"
                    overlayOn -> "Hide floating panel"
                    else -> "Show floating panel"
                },
                icon = Icons.Rounded.Layers
            ) {
                if (!serviceOn) {
                    ctx.startActivity(
                        Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    val s = ClickerService.instance
                    if (s != null) {
                        if (overlayOn) s.hideOverlay() else s.showOverlay()
                    }
                }
            }
        }
        if (count > 0) {
            Appear(5) {
                PrimaryButton("Save as script", Icons.Rounded.Save, filled = false) { showSave = true }
            }
        }
        Gap(8)
    }

    if (showSave) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Save script") },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) },
                    singleLine = true, placeholder = { Text("Script name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim().ifEmpty { "Script ${Store.scripts.size + 1}" }
                    Store.scripts.add(
                        0,
                        Script(n, Session.acts.map { a -> a.copy() }, Store.intervalMs(), Store.swipeMs(), Store.stopMode, Store.stopVal)
                    )
                    Store.persist()
                    showSave = false
                    Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSave = false }) { Text("Cancel") } }
        )
    }
}

private fun loadScript(ctx: Context, s: Script) {
    Session.acts.clear()
    Session.acts.addAll(s.acts.map { a -> a.copy() })
    Session.actCount.value = Session.acts.size
    Store.intervalVal = s.intervalMs; Store.intervalUnit = 0
    Store.swipeVal = s.swipeMs; Store.swipeUnit = 0
    Store.stopMode = s.stopMode; Store.stopVal = s.stopVal
    Store.persist()
    ClickerService.instance?.rebuildOverlay()
    Toast.makeText(ctx, "Loaded " + s.name, Toast.LENGTH_SHORT).show()
}

@Composable
fun ScriptsScreen() {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Appear(0) { Header("SCRIPTS", "Saved routines") }
        if (Store.scripts.isEmpty()) {
            Appear(1) {
                GlassCard {
                    Txt("No scripts yet", 17, FontWeight.Bold)
                    Gap(6)
                    Txt("Place points with the floating panel, then tap Save as script on the Clicker tab.", 14, color = pal.sub)
                }
            }
        }
        Store.scripts.toList().forEachIndexed { i, s ->
            key(s) {
                Appear(i + 1) {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Txt(s.name, 18, FontWeight.Bold)
                                Gap(3)
                                Txt("${s.acts.size} points · ${s.intervalMs} ms interval", 13, color = pal.sub)
                            }
                            Box(
                                Modifier.clip(CircleShape).bounceClick {
                                    Store.scripts.remove(s)
                                    Store.persist()
                                }.padding(10.dp)
                            ) { Icon(Icons.Rounded.Delete, null, tint = pal.sub) }
                        }
                        Gap(14)
                        PrimaryButton("Load", Icons.Rounded.PlayArrow) { loadScript(ctx, s) }
                    }
                }
            }
        }
        Gap(8)
    }
}

@Composable
fun ThemeTile(label: String, preview: Brush, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pal = LocalPal.current
    Column(modifier.bounceClick(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(64.dp, 92.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(preview)
                .border(if (selected) 3.dp else 1.dp, if (selected) pal.accent else pal.border, RoundedCornerShape(16.dp))
        )
        Gap(8)
        Txt(label, 13, if (selected) FontWeight.Bold else FontWeight.Normal, if (selected) pal.text else pal.sub)
    }
}

@Composable
fun SettingsScreen() {
    val pal = LocalPal.current
    val light = Color(0xFFF2F4F9)
    val dark = Color(0xFF141926)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Appear(0) { Header("SETTINGS", "Make it yours") }

        Appear(1) {
            GlassCard {
                Txt("Default settings", 19, FontWeight.Bold)
                Gap(3)
                Txt("Used every time you press play.", 13, color = pal.sub)
                Gap(18)
                DurationField("Interval", "Wait before the next action", Store.intervalVal, Store.intervalUnit) { v, u ->
                    Store.intervalVal = v; Store.intervalUnit = u; Store.persist()
                }
                Gap(20)
                DurationField("Swipe duration", "How long each swipe takes", Store.swipeVal, Store.swipeUnit) { v, u ->
                    Store.swipeVal = v; Store.swipeUnit = u; Store.persist()
                }
                Gap(20)
                Txt("Stop after", 17, FontWeight.SemiBold)
                Gap(10)
                Dropdown(listOf("Never stop", "After N cycles", "After N seconds"), Store.stopMode) { m ->
                    Store.stopMode = m; Store.persist()
                }
                if (Store.stopMode != 0) {
                    Gap(10)
                    NumField(Store.stopVal, Modifier.fillMaxWidth()) { v -> Store.stopVal = v; Store.persist() }
                }
            }
        }

        Appear(2) {
            GlassCard {
                Txt("Advanced", 19, FontWeight.Bold)
                Gap(14)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt("Anti-detection", 17, FontWeight.SemiBold)
                        Gap(3)
                        Txt("Randomizes timing, tap length and position slightly.", 13, color = pal.sub)
                    }
                    Switch(
                        checked = Store.antiDetect,
                        onCheckedChange = { Store.antiDetect = it; Store.persist() },
                        colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = Color.White)
                    )
                }
                Gap(20)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Txt("UI size", 17, FontWeight.SemiBold)
                    Txt("${Store.uiSize}%", 15, FontWeight.Bold, pal.accent)
                }
                Slider(
                    value = Store.uiSize.toFloat(),
                    onValueChange = { Store.uiSize = it.toInt() },
                    onValueChangeFinished = { Store.persist(); ClickerService.instance?.rebuildOverlay() },
                    valueRange = 70f..150f,
                    colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent)
                )
            }
        }

        Appear(3) {
            GlassCard {
                Txt("Appearance", 19, FontWeight.Bold)
                Gap(16)
                Txt("Mode", 15, FontWeight.SemiBold, pal.sub)
                Gap(10)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    ThemeTile("Light", Brush.linearGradient(listOf(light, light)), Store.themeMode == 1, Modifier) {
                        Store.themeMode = 1; Store.persist()
                    }
                    ThemeTile("Dark", Brush.linearGradient(listOf(dark, dark)), Store.themeMode == 2, Modifier) {
                        Store.themeMode = 2; Store.persist()
                    }
                    ThemeTile(
                        "System",
                        Brush.horizontalGradient(0f to light, 0.5f to light, 0.5f to dark, 1f to dark),
                        Store.themeMode == 0, Modifier
                    ) { Store.themeMode = 0; Store.persist() }
                }
                Gap(20)
                Txt("Highlight color", 15, FontWeight.SemiBold, pal.sub)
                Gap(10)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Store.highlights.forEachIndexed { i, c ->
                        val sel = Store.highlight == i
                        val ring by animateDpAsState(if (sel) 2.dp else 0.dp, tween(Store.ms(200)), label = "ring")
                        Box(
                            Modifier
                                .size(34.dp)
                                .border(ring, if (sel) pal.text else Color.Transparent, CircleShape)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .bounceClick { Store.highlight = i; Store.persist() }
                        )
                    }
                }
                Gap(8)
                Txt(Store.highlightNames[Store.highlight.coerceIn(0, 7)], 13, color = pal.sub)
            }
        }

        Appear(4) {
            GlassCard {
                Txt("Animation", 19, FontWeight.Bold)
                Gap(16)
                Txt("Page transition", 15, FontWeight.SemiBold, pal.sub)
                Gap(10)
                Segmented(listOf("Slide", "Fade", "Scale"), Store.transition) { Store.transition = it; Store.persist() }
                Gap(18)
                Txt("Animation speed", 15, FontWeight.SemiBold, pal.sub)
                Gap(10)
                Segmented(listOf("Slow", "Normal", "Fast"), Store.animSpeed) { Store.animSpeed = it; Store.persist() }
            }
        }
        Gap(8)
    }
}
