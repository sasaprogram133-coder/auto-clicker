package com.sasa.autoclicker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LuminaTheme { Root() } }
    }
}

@Composable
fun Root() {
    val pal = LocalPal.current
    var tab by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Box(
            Modifier
                .size(340.dp)
                .offset(x = (-90).dp, y = (-130).dp)
                .background(Brush.radialGradient(listOf(pal.accent.copy(alpha = 0.28f), Color.Transparent)), CircleShape)
        )
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val d = Store.ms(380)
                        val dir = if (targetState > initialState) 1 else -1
                        when (Store.transition) {
                            0 -> (slideInHorizontally(tween(d, easing = FastOutSlowInEasing)) { w -> w / 4 * dir } + fadeIn(tween(d))) togetherWith
                                    (slideOutHorizontally(tween(d, easing = FastOutSlowInEasing)) { w -> -w / 4 * dir } + fadeOut(tween(d / 2)))
                            1 -> fadeIn(tween(d)) togetherWith fadeOut(tween(d))
                            else -> (scaleIn(tween(d), initialScale = 0.92f) + fadeIn(tween(d))) togetherWith
                                    (scaleOut(tween(d), targetScale = 1.06f) + fadeOut(tween(d / 2)))
                        }
                    },
                    label = "page"
                ) { t ->
                    when (t) {
                        0 -> ClickerScreen()
                        1 -> ScriptsScreen()
                        else -> SettingsScreen()
                    }
                }
            }
            BottomBar(tab) { tab = it }
        }
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    val pal = LocalPal.current
    val items = listOf(
        Icons.Rounded.TouchApp to "Clicker",
        Icons.Rounded.Description to "Scripts",
        Icons.Rounded.Settings to "Settings"
    )
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(pal.surface)
            .border(1.dp, pal.border, RoundedCornerShape(30.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, item ->
            val sel = tab == i
            val bg by animateColorAsState(if (sel) pal.accent.copy(alpha = 0.18f) else Color.Transparent, tween(Store.ms(250)), label = "navbg")
            val fg by animateColorAsState(if (sel) pal.accent else pal.sub, tween(Store.ms(250)), label = "navfg")
            Row(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(bg)
                    .bounceClick { onTab(i) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(item.first, null, tint = fg)
                AnimatedVisibility(visible = sel) {
                    Txt(item.second, 14, FontWeight.Bold, fg, Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
