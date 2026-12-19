package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream

/** Stremio dodatak koji daje linkove (resurs "stream"). [url] = adresa njegovog manifest.json. */
data class StreamAddon(
    val id: String,
    val name: String,
    val url: String,
    val logo: String? = null,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
) {
    fun supports(type: String, id: String) = (types.isEmpty() || type in types) && (idPrefixes.isEmpty() || idPrefixes.any { id.startsWith(it) })
}

/** Jedan link iz dodatka. [raw] = originalni JSON (takav se i salje Stremio plejeru). */
data class StreamLink(
    val title: String,
    val quality: String?,
    val size: String?,
    val seeds: String?,
    val source: String,
    val raw: String,
)

data class Episode(val id: String, val season: Int, val number: Int, val title: String, val thumbnail: String?)

/** Spisak dodataka nije mogao da se procita iz Stremio aplikacije (nema root ADB-a ili Stremio nije otvaran). */
class StremioUnreadable : Exception("Stremio profile not readable")

/**
 * Stremio bez njegovog interfejsa: spisak dodataka iz same Stremio aplikacije na ovom TV-u (nalog koji je u njoj
 * prijavljen), linkovi iz dodatka (isti HTTP protokol koji koristi i Stremio) i adresa koja otvara PLEJER tacno
 * na izabranom linku. Maverick ne donosi nijedan dodatak: prikazuje samo one koje je korisnik sam instalirao.
 * Iz Stremijevog profila se uzima SAMO spisak dodataka; kljuc naloga i email se ne cuvaju i nigde ne salju.
 */
class StremioSource(context: Context) {
    private val prefs = context.getSharedPreferences("stremio", Context.MODE_PRIVATE)
    private val adb = LocalAdb.get(context)

    init {
        // Ranija prijava preko QR koda (drugi nalog) se brise.
        if (prefs.contains("auth")) prefs.edit().clear().apply()
    }

    /**
     * Stremijev server za pustanje (poseban proces) krece cim se otvori prozor sa linkovima, pa je spreman do izbora.
     * Ne trazi i ne preuzima nista. Trazi root ADB; gde ga nema, Stremio ga sam pokrene kao i do sada.
     */
    suspend fun warm() {
        val pkg = Providers.STREMIO.packageNames.first()
        adb.shellOrNull("pidof $pkg:stremio_server_process >/dev/null || am startservice -n $pkg/com.stremio.tv.ServerService >/dev/null 2>&1; true")
    }

    /** Broj dodataka iz poslednjeg citanja; null = jos nije procitano. */
    val knownAddons: Int? get() = prefs.getString(KEY_ADDONS, null)?.let { runCatching { parseAddons(JSONArray(it)).size }.getOrNull() }

    /** Dodaci naloga iz Stremio aplikacije; poslednji poznati spisak ako citanje ne uspe. */
    suspend fun addons(): List<StreamAddon> = withContext(Dispatchers.IO) {
        val xml = adb.shellOrNull(READ).orEmpty()
        val list = parseProfile(xml)
        if (list != null) prefs.edit().putString(KEY_ADDONS, list.toString()).apply()
        else DebugLog.log("stremio", "profile not readable (${xml.length} chars)")
        parseAddons(list ?: prefs.getString(KEY_ADDONS, null)?.let(::JSONArray) ?: throw StremioUnreadable())
    }

    /** Linkovi jednog dodatka, istim redom kao u Stremiju. */
    suspend fun streams(addon: StreamAddon, type: String, videoId: String): List<StreamLink> = withContext(Dispatchers.IO) {
        val base = addon.url.substringBeforeLast("/manifest.json")
        parseStreams(JSONObject(Http.get("$base/stream/$type/${Http.encode(videoId)}.json")), addon)
    }

    /** Epizode serije (Cinemeta), bez specijala i najavljenih koje jos nisu izasle. */
    suspend fun episodes(imdbId: String): List<Episode> = withContext(Dispatchers.IO) {
        parseEpisodes(JSONObject(Http.get("https://v3-cinemeta.strem.io/meta/series/$imdbId.json")), java.time.Instant.now().toString())
    }

    companion object {
        private const val CINEMETA = "https://v3-cinemeta.strem.io/manifest.json"
        private const val KEY_ADDONS = "addons"
        private val READ = Providers.STREMIO.packageNames.joinToString(" ", "grep -h 'name=\"profile\"' ", " 2>/dev/null; true") { "/data/data/$it/shared_prefs/core.xml" }

        /** Red `<string name="profile">{...}</string>` iz Stremijevih podesavanja -> samo polje "addons". */
        internal fun parseProfile(xml: String): JSONArray? {
            val raw = xml.substringAfter("<string name=\"profile\">", "").substringBefore("</string>").ifBlank { return null }
            val json = raw.replace("&quot;", "\"").replace("&apos;", "'").replace("&#10;", "\n").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            return runCatching { JSONObject(json).getJSONArray("addons") }.getOrNull()
        }

        internal fun parseAddons(list: JSONArray): List<StreamAddon> = (0 until list.length()).mapNotNull { i ->
            val o = list.optJSONObject(i) ?: return@mapNotNull null
            val m = o.optJSONObject("manifest") ?: return@mapNotNull null
            val url = o.optString("transportUrl")
            if (!url.endsWith("/manifest.json") || url.startsWith("http://127.0.0.1")) return@mapNotNull null
            val resources = m.optJSONArray("resources") ?: return@mapNotNull null
            // Resurs je ili "stream", ili {name: "stream", types: [...], idPrefixes: [...]}.
            val stream = (0 until resources.length()).map { resources.get(it) }
                .firstOrNull { it == "stream" || (it as? JSONObject)?.optString("name") == "stream" } ?: return@mapNotNull null
            val own = stream as? JSONObject
            StreamAddon(
                id = m.optString("id"),
                name = m.optString("name").ifBlank { m.optString("id") },
                url = url,
                logo = m.optString("logo").takeIf { it.startsWith("http") },
                types = strings(own?.optJSONArray("types") ?: m.optJSONArray("types")),
                idPrefixes = strings(own?.optJSONArray("idPrefixes") ?: m.optJSONArray("idPrefixes")),
            )
        }.distinctBy { it.url }

        private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

        private val QUALITY = Regex("\\b(2160p|4K|1440p|1080p|720p|480p|360p)\\b", RegexOption.IGNORE_CASE)
        private val SIZE = Regex("\\b(\\d+(?:[.,]\\d+)?)\\s?(GB|MB|GiB|MiB)\\b", RegexOption.IGNORE_CASE)
        private val SEEDS = Regex("(?:👤|👥|🌱|seeders?:?)\\s*(\\d+)", RegexOption.IGNORE_CASE)

        internal fun parseStreams(json: JSONObject, addon: StreamAddon): List<StreamLink> {
            val a = json.optJSONArray("streams") ?: return emptyList()
            return (0 until a.length()).mapNotNull { i ->
                val s = a.optJSONObject(i) ?: return@mapNotNull null
                if (listOf("infoHash", "url", "ytId").none { s.has(it) }) return@mapNotNull null
                val name = s.optString("name")
                val text = s.optString("description").ifBlank { s.optString("title") }
                val all = "$name\n$text"
                val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
                val quality = QUALITY.find(all)?.value?.let { if (it.equals("4k", true) || it.equals("2160p", true)) "4K" else it.lowercase() }
                StreamLink(
                    title = lines.firstOrNull() ?: name.replace('\n', ' '),
                    quality = quality,
                    size = SIZE.find(all)?.value,
                    seeds = SEEDS.find(all)?.groupValues?.get(1),
                    source = name.lines().firstOrNull { it.isNotBlank() }?.trim() ?: addon.name,
                    raw = s.toString(),
                )
            }
        }

        internal fun parseEpisodes(json: JSONObject, now: String): List<Episode> {
            val v = json.optJSONObject("meta")?.optJSONArray("videos") ?: return emptyList()
            return (0 until v.length()).map { v.getJSONObject(it) }.mapNotNull { o ->
                val season = o.optInt("season", 0)
                val number = o.optInt("episode", o.optInt("number", 0))
                val released = o.optString("released")
                if (season < 1 || number < 1 || (released.isNotBlank() && released > now)) return@mapNotNull null
                Episode(o.getString("id"), season, number, o.optString("name").ifBlank { o.optString("title") }, o.optString("thumbnail").ifBlank { null })
            }.sortedWith(compareBy({ it.season }, { it.number }))
        }

        /**
         * Adresa Stremio plejera za tacno ovaj link:
         * `stremio:///player/{stream}/{dodatak}/{cinemeta}/{tip}/{naslov}/{video}`; stream = base64(zlib(JSON)), kao stremio-core.
         */
        fun playerUri(link: StreamLink, addon: StreamAddon, type: String, metaId: String, videoId: String): String {
            val packed = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(link.raw.toByteArray()) } }.toByteArray()
            val stream = java.util.Base64.getEncoder().encodeToString(packed)
            return "stremio:///player/" + listOf(stream, addon.url, CINEMETA, type, metaId, videoId).joinToString("/") { Http.encode(it) }
        }

        /** Ako plejer ne primi link: detalji naslova u Stremiju. */
        fun detailUri(type: String, metaId: String, videoId: String) = "stremio:///detail/$type/$metaId/${Http.encode(videoId)}"
    }
}
