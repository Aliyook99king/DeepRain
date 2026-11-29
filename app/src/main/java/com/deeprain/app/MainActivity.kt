package com.deeprain.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

val Navy = Color(0xFF0B1026)
val Indigo = Color(0xFF1B1750)
val Teal = Color(0xFF5EEAD4)
val Ice = Color(0xFFA5C8FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundEngine.init(applicationContext)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent { DeepRainTheme { App() } }
    }
}

@Composable
fun DeepRainTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Teal, secondary = Ice, background = Navy, surface = Indigo, onPrimary = Navy
        ),
        content = content
    )
}

@Composable
fun App() {
    var tab by remember { mutableIntStateOf(0) }
    var sleep by remember { mutableStateOf(false) }
    val tabs = listOf("🎧" to "Sounds", "🎚️" to "Mixer", "⏳" to "Timer", "✨" to "Presets")
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, Indigo, Navy)))) {
            RainBackground()
            if (sleep) {
                SleepScreen { sleep = false }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        NavigationBar(containerColor = Color(0x990B1026)) {
                            tabs.forEachIndexed { i, t ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Text(t.first, fontSize = 20.sp) },
                                    label = { Text(t.second) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedTextColor = Teal,
                                        unselectedTextColor = Ice,
                                        indicatorColor = Color(0x335EEAD4)
                                    )
                                )
                            }
                        }
                    }
                ) { pad ->
                    Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("DeepRain", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Text("Rain sounds for deep sleep", fontSize = 13.sp, color = Ice)
                            }
                            FilledTonalButton(onClick = { sleep = true }) { Text("🌙 Sleep") }
                        }
                        when (tab) {
                            0 -> SoundsTab()
                            1 -> MixerTab()
                            2 -> TimerTab()
                            else -> PresetsTab()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Glass(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    var m = modifier.fillMaxWidth().clip(shape)
        .background(Color(0x1FFFFFFF))
        .border(1.dp, if (active) Teal else Color(0x26FFFFFF), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

@Composable
fun RainBackground() {
    val t by rememberInfiniteTransition(label = "rain").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )
    val drops = remember { List(45) { Triple(Random.nextFloat(), Random.nextFloat(), 1 + Random.nextInt(3)) } }
    Canvas(Modifier.fillMaxSize()) {
        drops.forEach { (x, y0, speed) ->
            val y = ((y0 + t * speed) % 1f) * size.height
            val px = x * size.width
            drawLine(Color(0x33A5C8FF), Offset(px, y), Offset(px - 6f, y + 40f), 2f)
        }
    }
}

@Composable
fun SoundsTab() {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Glass {
                Text("Rain Intensity", fontWeight = FontWeight.SemiBold)
                Slider(value = SoundEngine.intensity, onValueChange = { SoundEngine.changeIntensity(it) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Drizzle", fontSize = 12.sp, color = Ice)
                    Text("Downpour", fontSize = 12.sp, color = Ice)
                }
            }
        }
        gridItems(SoundEngine.sounds) { s ->
            val v = SoundEngine.volumes[s.id] ?: 0f
            Glass(active = v > 0f, onClick = { SoundEngine.toggle(s.id) }) {
                Text(s.icon, fontSize = 32.sp)
                Spacer(Modifier.height(6.dp))
                Text(s.name, fontWeight = FontWeight.Medium)
                Text(
                    if (v > 0f) "Playing" else "Tap to play",
                    fontSize = 12.sp,
                    color = if (v > 0f) Teal else Ice
                )
            }
        }
    }
}

@Composable
fun MixerTab() {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { SoundEngine.saveMix() }) { Text("💾 Save Mix") }
                OutlinedButton(onClick = { SoundEngine.stopAll() }) { Text("⏹ Stop All") }
            }
        }
        if (SoundEngine.mixNames.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SoundEngine.mixNames.toList()) { n ->
                        FilledTonalButton(onClick = { SoundEngine.loadMix(n) }) { Text(n) }
                    }
                }
            }
        }
        items(SoundEngine.sounds) { s ->
            Glass {
                Text("${s.icon} ${s.name}")
                Slider(
                    value = SoundEngine.volumes[s.id] ?: 0f,
                    onValueChange = { SoundEngine.setVolume(s.id, it) }
                )
            }
        }
    }
}

@Composable
fun TimerTab() {
    val left = SoundEngine.secondsLeft
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Glass {
            Text("Sleep Timer", fontWeight = FontWeight.SemiBold)
            Text(
                if (left > 0) "%02d:%02d".format(left / 60, left % 60) else "Off",
                fontSize = 44.sp, fontWeight = FontWeight.Light, color = Teal
            )
            Text("Sound fades out gently in the last 30 seconds", fontSize = 12.sp, color = Ice)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(listOf(15, 30, 45, 60, 90)) { m ->
                FilledTonalButton(onClick = { SoundEngine.startTimer(m) }) { Text("$m min") }
            }
        }
        if (left > 0) {
            OutlinedButton(onClick = { SoundEngine.cancelTimer() }) { Text("Cancel timer") }
        }
    }
}

@Composable
fun PresetsTab() {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        items(SoundEngine.presets) { p ->
            Glass(onClick = { SoundEngine.applyMix(p.mix) }) {
                Text("${p.icon}  ${p.name}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Text("Tap to play this mix", fontSize = 12.sp, color = Ice)
            }
        }
    }
}

@Composable
fun SleepScreen(onExit: () -> Unit) {
    val time by produceState(initialValue = "") {
        while (true) {
            value = SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date())
            delay(10_000)
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black).clickable { onExit() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, fontSize = 72.sp, fontWeight = FontWeight.Thin, color = Color(0x66A5C8FF))
            if (SoundEngine.secondsLeft > 0) {
                Text("Timer: ${SoundEngine.secondsLeft / 60} min left", color = Color(0x445EEAD4))
            }
            Spacer(Modifier.height(24.dp))
            Text("Tap to wake", fontSize = 12.sp, color = Color(0x33FFFFFF))
        }
    }
}
