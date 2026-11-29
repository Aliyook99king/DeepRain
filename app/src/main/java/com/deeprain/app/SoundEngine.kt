package com.deeprain.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaPlayer
import android.os.PowerManager
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*

data class Sound(val id: String, val name: String, val icon: String)
data class Preset(val name: String, val icon: String, val mix: Map<String, Float>)

object SoundEngine {
    val sounds = listOf(
        Sound("light_rain", "Light Rain", "🌦️"),
        Sound("heavy_rain", "Heavy Rain", "🌧️"),
        Sound("thunderstorm", "Thunderstorm", "⛈️"),
        Sound("tin_roof", "Tin Roof", "🏠"),
        Sound("window_rain", "Window Rain", "🪟"),
        Sound("forest", "Forest", "🌲"),
        Sound("ocean_waves", "Ocean Waves", "🌊"),
        Sound("fireplace", "Fireplace", "🔥"),
        Sound("wind", "Wind", "🍃"),
        Sound("crickets", "Crickets", "🦗")
    )
    val presets = listOf(
        Preset("Deep Sleep", "😴", mapOf("light_rain" to .6f, "wind" to .2f, "crickets" to .15f)),
        Preset("Study Focus", "📚", mapOf("light_rain" to .5f, "forest" to .3f)),
        Preset("Meditation", "🧘", mapOf("ocean_waves" to .5f, "wind" to .25f)),
        Preset("Baby Calm", "👶", mapOf("window_rain" to .4f, "fireplace" to .2f)),
        Preset("Storm Night", "⛈️", mapOf("heavy_rain" to .7f, "thunderstorm" to .5f, "wind" to .3f))
    )

    val volumes = mutableStateMapOf<String, Float>()
    val mixNames = mutableStateListOf<String>()
    var master by mutableFloatStateOf(1f)
        private set
    var secondsLeft by mutableIntStateOf(0)
        private set
    var intensity by mutableFloatStateOf(0.3f)
        private set

    private val players = HashMap<String, MediaPlayer>()
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(Dispatchers.Main)
    private var timerJob: Job? = null

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx
        prefs = ctx.getSharedPreferences("mixes", Context.MODE_PRIVATE)
        mixNames.addAll(prefs.all.keys.filter { it.startsWith("mix_") }.map { it.removePrefix("mix_") }.sorted())
    }

    fun setVolume(id: String, v: Float) {
        val vol = v.coerceIn(0f, 1f)
        volumes[id] = vol
        if (vol <= 0.01f) {
            release(id)
        } else {
            val p = players[id] ?: create(id) ?: return
            p.setVolume(vol * master, vol * master)
            if (!p.isPlaying) p.start()
        }
        syncService()
    }

    private fun create(id: String): MediaPlayer? = try {
        app.assets.openFd("sounds/$id.mp3").use { afd ->
            MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                isLooping = true
                setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK)
                prepare()
            }
        }.also { players[id] = it }
    } catch (e: Exception) {
        null
    }

    private fun release(id: String) {
        players.remove(id)?.let {
            try { it.stop() } catch (_: Exception) {}
            it.release()
        }
    }

    private fun applyMaster() {
        players.forEach { (id, p) ->
            val v = (volumes[id] ?: 0f) * master
            p.setVolume(v, v)
        }
    }

    private fun syncService() {
        val i = Intent(app, PlaybackService::class.java)
        if (players.isNotEmpty()) ContextCompat.startForegroundService(app, i) else app.stopService(i)
    }

    fun toggle(id: String) = setVolume(id, if ((volumes[id] ?: 0f) > 0f) 0f else 0.7f)

    fun changeIntensity(i: Float) {
        intensity = i
        setVolume("light_rain", 1f - i)
        setVolume("heavy_rain", i)
    }

    fun applyMix(mix: Map<String, Float>) = sounds.forEach { setVolume(it.id, mix[it.id] ?: 0f) }

    fun stopAll() {
        timerJob?.cancel()
        secondsLeft = 0
        sounds.forEach { setVolume(it.id, 0f) }
        master = 1f
    }

    fun startTimer(minutes: Int) {
        timerJob?.cancel()
        master = 1f
        applyMaster()
        secondsLeft = minutes * 60
        timerJob = scope.launch {
            while (secondsLeft > 0) {
                delay(1000)
                secondsLeft--
                if (secondsLeft in 1..30) {
                    master = secondsLeft / 30f
                    applyMaster()
                }
            }
            stopAll()
        }
    }

    fun cancelTimer() {
        timerJob?.cancel()
        secondsLeft = 0
        master = 1f
        applyMaster()
    }

    fun saveMix() {
        val active = volumes.filter { it.value > 0.01f }
        if (active.isEmpty()) return
        val name = "Mix ${mixNames.size + 1}"
        prefs.edit().putString("mix_$name", active.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
        mixNames.add(name)
    }

    fun loadMix(name: String) {
        val raw = prefs.getString("mix_$name", "") ?: ""
        val m = raw.split(",").filter { ":" in it }.associate {
            val (k, v) = it.split(":")
            k to v.toFloat()
        }
        applyMix(m)
    }
}
