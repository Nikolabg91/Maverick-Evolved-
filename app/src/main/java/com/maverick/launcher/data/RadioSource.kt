package com.maverick.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** Internet radio stanice iz besplatnog radio-browser.info kataloga (bez API kljuca). */
object RadioSource {
    val RADIO = Provider("radio", "Radio", "RADIO", 0xFF3A4150)
    private val servers = listOf("de1", "fi1", "de2", "nl1")

    /** Blokirajuce (Dispatchers.IO). Najslusanije stanice cije ime odgovara upitu. */
    fun search(query: String, limit: Int = 20): List<ContentItem> {
        val path = "/json/stations/search?name=${Http.encode(query)}&limit=$limit&hidebroken=true&order=clickcount&reverse=true"
        for (s in servers) {
            val body = runCatching { Http.get("https://$s.api.radio-browser.info$path") }.getOrNull() ?: continue
            val a = JSONArray(body)
            return (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val url = o.optString("url_resolved").ifBlank { o.optString("url") }.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                val tags = o.optString("tags").split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(2)
                ContentItem(
                    id = "radio:" + o.optString("stationuuid"),
                    title = o.optString("name").trim(),
                    type = ContentType.MUSIC,
                    year = null,
                    origin = RADIO,
                    source = RADIO,
                    imageUrl = o.optString("favicon").takeIf { it.startsWith("http") },
                    subtitle = (listOf(o.optString("country")).filter { it.isNotBlank() } + tags).joinToString(" · ").ifBlank { null },
                    launchUri = url,
                )
            }.distinctBy { it.title.lowercase() }
        }
        return emptyList()
    }
}

fun ContentItem.isRadio() = id.startsWith("radio:")

/** Pusta radio stream u samom launcheru (bez otvaranja aplikacije). Staje kad druga aplikacija uzme zvuk. */
object RadioPlayer {
    private val _playing = MutableStateFlow<ContentItem?>(null)
    /** Stanica koja trenutno svira (ili se ucitava). */
    val playing: StateFlow<ContentItem?> = _playing.asStateFlow()
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private lateinit var audio: AudioManager

    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    fun play(context: Context, item: ContentItem) {
        val url = item.launchUri ?: return
        stop()
        audio = context.getSystemService(AudioManager::class.java)
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS) stop() }.build()
        if (audio.requestAudioFocus(req) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        focus = req
        _playing.value = item
        player = MediaPlayer().apply {
            setAudioAttributes(attrs)
            setOnPreparedListener { it.start() }
            setOnErrorListener { _, _, _ -> stop(); true }
            runCatching { setDataSource(url); prepareAsync() }.onFailure { stop() }
        }
    }

    /** Pauza/nastavak (taster Play/Pause dok je launcher napred). false = radio ne svira. */
    fun toggle(): Boolean {
        val p = player ?: return false
        runCatching { if (p.isPlaying) p.pause() else p.start() }
        return true
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
        _playing.value = null
    }
}
