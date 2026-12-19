package com.maverick.launcher.data

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One ALSA playback device, e.g. card "PCH" device 3 = "HDMI 0". */
data class AudioPcm(val cardId: String, val card: Int, val device: Int, val name: String) {
    val key: String get() = "$cardId#$device"
    val isHdmi: Boolean get() = name.contains("HDMI", true) || name.contains("DP", false)
    val pcm: String get() = "pcmC${card}D${device}p"
}

data class AudioState(
    val loaded: Boolean = false,
    val outputs: List<AudioPcm> = emptyList(),
    /** Output the audio HAL is set to now (`hal.audio.out`), null = HAL default. */
    val active: AudioPcm? = null,
    /** Name of the TV/monitor on HDMI (ELD), if any. */
    val monitor: String? = null,
    val volume: Int = 0,
    val maxVolume: Int = 15,
)

/**
 * Sound output on Android-x86 boxes (the audio HAL plays to the ALSA device in `hal.audio.out`).
 * Setting is in [DeviceState.audioOutput]: null = Maverick does not touch it, [AUTO] = HDMI when a TV is
 * connected, else analog; or a fixed [AudioPcm.key]. Applied through local ADB (root shell) when chosen and
 * at every boot, so no separate audio app is needed.
 */
object AudioControl {
    const val AUTO = "auto"
    private const val BOOT_WINDOW_MS = 3 * 60_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun scan(context: Context): AudioState {
        val am = context.getSystemService(AudioManager::class.java)
        val base = AudioState(
            loaded = true,
            volume = am.getStreamVolume(AudioManager.STREAM_MUSIC),
            maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
        val out = LocalAdb.get(context).shellOrNull(
            "cat /proc/asound/cards; echo '=='; cat /proc/asound/pcm; echo '=='; " +
                "cat /proc/asound/card*/eld* 2>/dev/null | grep -E 'monitor_present|monitor_name'; echo '=='; getprop hal.audio.out",
        ) ?: return base
        val parts = out.split("==")
        val cards = Regex("""^\s*(\d+)\s+\[(\S+)\s*]""", RegexOption.MULTILINE).findAll(parts.getOrElse(0) { "" })
            .associate { it.groupValues[1].toInt() to it.groupValues[2] }
        val outputs = parts.getOrElse(1) { "" }.lines().mapNotNull { line ->
            val m = Regex("""^(\d+)-(\d+): ([^:]+?) :.*playback""").find(line.trim()) ?: return@mapNotNull null
            val card = m.groupValues[1].toInt()
            AudioPcm(cards[card] ?: card.toString(), card, m.groupValues[2].toInt(), m.groupValues[3].trim())
        }
        val eld = parts.getOrElse(2) { "" }
        val monitor = Regex("""monitor_name\s+(.+)""").find(eld)?.groupValues?.get(1)?.trim()
            ?: if (Regex("""monitor_present\s+1""").containsMatchIn(eld)) "" else null
        val prop = parts.getOrElse(3) { "" }.trim()
        return base.copy(outputs = outputs, active = outputs.find { it.pcm == prop }, monitor = monitor)
    }

    /** Which device a setting means right now. */
    fun resolve(choice: String?, state: AudioState): AudioPcm? = when (choice) {
        null -> null
        AUTO -> if (state.monitor != null) state.outputs.firstOrNull { it.isHdmi } ?: state.outputs.firstOrNull()
        else state.outputs.firstOrNull { !it.isHdmi } ?: state.outputs.firstOrNull()
        else -> state.outputs.find { it.key == choice }
    }

    /** Sets the output (restarts audioserver only if it changes) and optionally opens the ALSA mixer fully. */
    suspend fun apply(context: Context, choice: String?, mixer: Boolean): AudioPcm? {
        val state = scan(context)
        val target = resolve(choice, state) ?: return null
        val c = target.card
        val cmd = buildList {
            if (mixer) {
                add("for i in 0 1 2 3 4 5 6 7 8 9; do alsa_amixer -c $c set 'IEC958',\$i on; done")
                listOf("Master", "Headphone", "Speaker", "PCM").forEach { add("alsa_amixer -c $c set $it 100% unmute") }
                add("alsa_amixer -c $c set SPO unmute; alsa_amixer -c $c set IEC958 on")
            }
            if (target.isHdmi) add("setprop hal.audio.primary.hdmi 1; setprop hal.audio.out.hdmi ${target.pcm}")
            add("setprop hal.audio.out ${target.pcm}")
            if (state.active?.pcm != target.pcm) add("killall audioserver || pkill audioserver")
        }.joinToString("; ") { "($it) >/dev/null 2>&1" }
        DebugLog.log("audio", "output ${target.key} (${target.name}), choice=$choice, mixer=$mixer")
        LocalAdb.get(context).shell(cmd)
        return target
    }

    fun setVolume(context: Context, delta: Int): Int {
        val am = context.getSystemService(AudioManager::class.java)
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (delta > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_PLAY_SOUND)
        return am.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    fun testTone() {
        runCatching {
            val tone = android.media.ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tone.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 600)
            scope.launch { delay(900); tone.release() }
        }
    }

    /** At boot: apply the saved output once the system has settled (after other audio helpers). */
    fun startBoot(context: Context) {
        val app = context.applicationContext
        if (SystemClock.elapsedRealtime() > BOOT_WINDOW_MS) return
        scope.launch {
            val d = SettingsRepository.get(app).device.value
            val choice = d.audioOutput ?: return@launch
            delay((20_000 - SystemClock.elapsedRealtime()).coerceAtLeast(2_000))
            repeat(3) {
                if (runCatching { apply(app, choice, d.audioMixer) }.getOrNull() != null) return@launch
                delay(15_000)
            }
        }
    }
}
