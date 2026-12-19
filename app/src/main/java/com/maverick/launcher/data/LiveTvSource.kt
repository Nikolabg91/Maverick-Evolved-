package com.maverick.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.xml.parsers.SAXParserFactory

data class GuideChannel(val id: String, val name: String, val logo: String?)
data class GuideProgram(
    val channel: String, val start: Long, val stop: Long, val title: String,
    val category: String?, val image: String?, val description: String?,
)

/** TV vodic (kanali + emisije narednih sati), vec sveden na ono sto launcher prikazuje. */
class TvGuide(val channels: List<GuideChannel>, programs: List<GuideProgram>) {
    val byChannel: Map<String, List<GuideProgram>> = programs.groupBy { it.channel }.mapValues { (_, l) -> l.sortedBy { it.start } }
    val end: Long = programs.maxOfOrNull { it.stop } ?: 0L
    /** Na kojim kanalima ide koja emisija (racuna se tek kad prvi put zatreba). */
    internal val carriers: Map<ShowKey, Set<String>> by lazy { programs.groupBy({ showKey(it.title, it.image) }, { it.channel }).mapValues { it.value.toSet() } }

    fun now(channel: String, at: Long): GuideProgram? = byChannel[channel]?.firstOrNull { at >= it.start && at < it.stop }
    fun next(channel: String, at: Long): GuideProgram? = byChannel[channel]?.firstOrNull { it.start > at }
}

/**
 * "TV uzivo": sta je trenutno na kanalima (javni XMLTV vodic za Srbiju; EON kanali u njemu imaju iste nazive
 * emisija i slike kao EON) + otvaranje kanala direktno u podrazumevanoj TV aplikaciji.
 */
class LiveTvSource(private val context: Context) {
    private val file = File(context.filesDir, "feed/guide.json")
    private val lock = Mutex()
    private val prefs = context.getSharedPreferences("live_tv", Context.MODE_PRIVATE)

    @Volatile var guide: TvGuide? = null
        private set(value) { field = value?.let(::withLogos) }

    /** Logotipi kanala su u APK-u (assets/logos): adrese logotipa iz vodica vise ne postoje (404). */
    private val logos: Set<String> by lazy { runCatching { context.assets.list("logos") }.getOrNull().orEmpty().toSet() }

    private fun withLogos(g: TvGuide) = TvGuide(
        g.channels.map { c -> c.copy(logo = logoFile(c.name).takeIf { it in logos }?.let { "file:///android_asset/logos/$it" }) },
        g.byChannel.values.flatten(),
    )

    /** Vodic sa diska odmah; nov se preuzima na 8 h ili kad stari istekne. Vraca true ako se vodic promenio. */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            var changed = false
            val from = System.currentTimeMillis()
            if (guide == null) runCatching { GuideJson.read(JSONObject(file.readText())) }.getOrNull()?.let { guide = it; changed = true; DebugLog.log("guide", "from disk in ${System.currentTimeMillis() - from} ms") }
            val now = System.currentTimeMillis()
            val stale = guide == null || now - prefs.getLong(KEY_AT, 0) > MAX_AGE_MS || (guide?.end ?: 0) < now + 2 * HOUR
            if (stale && now - lastTry > RETRY_MS) {
                lastTry = now
                runCatching { download(now) }
                    .onSuccess { g ->
                        if (g.channels.isNotEmpty()) {
                            guide = g
                            DebugLog.log("guide", "downloaded in ${System.currentTimeMillis() - now} ms, ${g.channels.size} channels")
                            changed = true
                            file.parentFile?.mkdirs()
                            file.writeText(GuideJson.write(g).toString())
                            prefs.edit().putLong(KEY_AT, now).apply()
                        }
                    }
                    .onFailure { DebugLog.log("guide", "download failed", it) }
            }
            changed
        }
    }

    private var lastTry = 0L

    private fun download(now: Long): TvGuide {
        val conn = URL(GUIDE_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        return try {
            GZIPInputStream(conn.inputStream.buffered(1 shl 16)).use { parseXmltv(it, now) }
        } finally {
            conn.disconnect()
        }
    }

    /** Kanali gledani iz Mavericka, poslednji prvi. */
    fun recent(): List<String> = prefs.getString(KEY_RECENT, "").orEmpty().split('|').filter { it.isNotBlank() }

    fun favorites(): Set<String> = prefs.getStringSet(KEY_FAV, emptySet()).orEmpty()

    fun toggleFavorite(channel: String) {
        val f = favorites()
        prefs.edit().putStringSet(KEY_FAV, if (channel in f) f - channel else f + channel).apply()
    }

    fun markWatched(channel: String) =
        prefs.edit().putString(KEY_RECENT, (listOf(channel) + (recent() - channel)).take(12).joinToString("|")).apply()

    /** Police za TV uzivo; naslovi su kljucevi ("now", "channels"...), prevode se pri prikazu. */
    fun feed(tvApp: Provider?, at: Long = System.currentTimeMillis()): MediaFeed {
        val g = guide ?: return MediaFeed(loading = true)
        return liveFeed(g, at, tvApp, recent(), favorites())
    }

    // ---------- Otvaranje kanala ----------

    /** Namera koja otvara bas ovaj kanal, ili null ako TV aplikacija to ne podrzava / kanal nije pronadjen. */
    suspend fun channelIntent(item: ContentItem, tvPackage: String): Intent? = withContext(Dispatchers.IO) {
        val channel = item.channelId ?: return@withContext null
        if (tvPackage !in Providers.EON.packageNames) return@withContext tifIntent(item, tvPackage)
        val id = eonChannelId(channel) ?: return@withContext null
        // Isti link koji EON sam pravi za "gledaj dalje": plejer odmah na zadatom kanalu.
        Intent(Intent.ACTION_MAIN)
            .setClassName(tvPackage, "com.ug.eon.android.tv.TvActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("deepLink", "watchNext")
            .putExtra("deepLinkData", JSONObject().put("type", "EVENT").put("id", 0).put("channelId", id).toString())
    }

    /** Broj kanala u EON-u: zapamcen, ili preko EON-ove javne pretrage po emisijama tog kanala ([pickChannel]). */
    suspend fun eonChannelId(channel: String): Int? = withContext(Dispatchers.IO) {
        prefs.getInt(KEY_EON + channel, 0).takeIf { it > 0 }?.let { return@withContext it }
        val g = guide ?: return@withContext null
        val start = System.currentTimeMillis()
        val shows = g.tellingShows(channel, start)
        val hits = HashMap<ShowKey, Set<Int>>()
        // Obicno su dovoljne tri emisije; ostale samo ako jos nije jasno.
        var pick: ChannelPick? = null
        for (part in listOf(shows.take(3), shows.drop(3).take(8))) {
            if (part.isEmpty()) break
            coroutineScope { part.map { (key, title) -> async { key to eonSearch(title).filter { it.key == key }.map { it.channelId }.toSet() } }.awaitAll() }
                .let { hits.putAll(it) }
            pick = pickChannel(hits, g.carriers)
            if (pick?.sure == true) break
        }
        DebugLog.log("eon", "channel '$channel': $pick from ${hits.size} shows in ${System.currentTimeMillis() - start} ms")
        pick?.also { if (it.sure) prefs.edit().putInt(KEY_EON + channel, it.id).apply() }?.id
    }

    private data class EonHit(val key: ShowKey, val channelId: Int)

    private fun eonSearch(query: String): List<EonHit> = runCatching {
        context.contentResolver.query(Uri.parse("content://$EON_SEARCH/livetv/search_suggest_query"), null, null, arrayOf(query), null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    fun col(n: String) = c.getColumnIndex(n).takeIf { it >= 0 }?.let { c.getString(it) }
                    val id = runCatching { JSONObject(col("suggest_intent_data").orEmpty()).getInt("channelId") }.getOrNull() ?: continue
                    add(EonHit(showKey(col("suggest_text_1").orEmpty(), col("suggest_result_card_image")), id))
                }
            }
        }.orEmpty()
    }.onFailure { DebugLog.log("eon", "search failed", it) }.getOrDefault(emptyList())

    /** Ostale TV aplikacije: kanali objavljeni u Android TV bazi (Live Channels / TIF), po nazivu. */
    private fun tifIntent(item: ContentItem, tvPackage: String): Intent? = runCatching {
        val want = normalizeChannel(item.channelId.orEmpty())
        context.contentResolver.query(TIF_CHANNELS, arrayOf("_id", "display_name", "package_name", "type"), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(3) != "TYPE_PREVIEW" && c.getString(2) == tvPackage && normalizeChannel(c.getString(1).orEmpty()) == want) {
                    return@use Intent(Intent.ACTION_VIEW, android.content.ContentUris.withAppendedId(TIF_CHANNELS, c.getLong(0)))
                }
            }
            null
        }
    }.getOrNull()

    private companion object {
        const val GUIDE_URL = "https://epgshare01.online/epgshare01/epg_ripper_RS1.xml.gz"
        const val EON_SEARCH = "com.ug.eon.android.tv.searchintegration"
        val TIF_CHANNELS: Uri = Uri.parse("content://android.media.tv/channel")
        const val KEY_AT = "guide_at"
        const val KEY_RECENT = "recent"
        const val KEY_FAV = "favorites"
        const val KEY_EON = "eon_"
        const val HOUR = 3600_000L
        const val MAX_AGE_MS = 8 * HOUR
        const val RETRY_MS = 10 * 60_000L
    }
}

/** Emisija po naslovu i slici: vodic i EON koriste iste slike, pa su "Vesti" sa dva kanala dve razlicite emisije. */
internal data class ShowKey(val title: String, val image: String)

internal fun showKey(title: String, image: String?) = ShowKey(
    title.lowercase(),
    image.orEmpty().substringAfterLast('/').substringBeforeLast('.').removeSuffix("_xl").removeSuffix("_stb").replace('-', '_'),
)

/** Emisije kanala koje ga najbolje razlikuju (one koje daje najmanje drugih kanala), sa naslovom za pretragu. */
internal fun TvGuide.tellingShows(channel: String, now: Long): List<Pair<ShowKey, String>> =
    byChannel[channel].orEmpty().filter { it.stop > now && it.title.isNotBlank() }
        .map { showKey(it.title, it.image) to it.title }.distinctBy { it.first }
        .sortedBy { carriers[it.first]?.size ?: 1 }

internal data class ChannelPick(val id: Int, val sure: Boolean)

/** Svaka emisija glasa za kanale na kojima je EON nalazi; emisija koja ide na vise kanala vredi srazmerno manje. */
internal fun pickChannel(hits: Map<ShowKey, Set<Int>>, carriers: Map<ShowKey, Set<String>>): ChannelPick? {
    val votes = HashMap<Int, Double>()
    for ((show, ids) in hits) for (id in ids) votes.merge(id, 1.0 / ids.size / (carriers[show]?.size ?: 1).coerceAtLeast(1), Double::plus)
    val top = votes.entries.sortedWith(compareBy({ -it.value }, { it.key })).take(2)
    val best = top.firstOrNull()?.takeIf { it.value >= 0.3 } ?: return null
    return ChannelPick(best.key, sure = top.size == 1 || top[1].value <= best.value * 0.6)
}

private const val KEEP_AHEAD_MS = 20 * 3600_000L

/** "Arena Sport 1 HD (RS)" -> "Arena Sport 1". */
internal fun cleanChannel(name: String): String =
    name.replace(Regex("\\([^)]*\\)/?|\\bHD\\b|\\bex\\w+"), " ").replace(Regex("\\s+"), " ").trim().trimEnd('/')

internal fun normalizeChannel(name: String): String = cleanChannel(name).lowercase().filter { it.isLetterOrDigit() }

/** "TV Užice" -> "tvuzice.webp" (naziv fajla bez kvacica). */
internal fun logoFile(name: String): String =
    java.text.Normalizer.normalize(normalizeChannel(name).replace('đ', 'd'), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "") + ".webp"

private val ADULT = Regex("adult|erotic|brazzers|hustler|playboy|dorcel|private tv|babes|dusk|bang ?u|reality king|odrasl", RegexOption.IGNORE_CASE)

/** XMLTV (60 MB raspakovano) se cita redom, u memoriji ostaje samo narednih ~20 h za kanale iz EON ponude. */
internal fun parseXmltv(input: InputStream, now: Long): TvGuide {
    val names = LinkedHashMap<String, GuideChannel>()
    val programs = ArrayList<GuideProgram>()
    val eonChannels = HashSet<String>()
    val handler = object : DefaultHandler() {
        val text = StringBuilder()
        /** Vodic pominje xmltv.dtd, koji ne postoji: nista se ne ucitava sa strane. */
        override fun resolveEntity(publicId: String?, systemId: String?) = org.xml.sax.InputSource("".reader())
        var id = ""; var start = 0L; var stop = 0L; var keep = false
        var title = ""; var category: String? = null; var icon: String? = null; var desc: String? = null; var name = ""
        override fun startElement(uri: String?, local: String?, q: String, a: Attributes) {
            text.setLength(0)
            when (q) {
                "channel" -> { id = a.getValue("id").orEmpty(); name = ""; icon = null }
                "programme" -> {
                    id = a.getValue("channel").orEmpty()
                    start = xmltvTime(a.getValue("start")); stop = xmltvTime(a.getValue("stop"))
                    keep = stop > now && start < now + KEEP_AHEAD_MS
                    title = ""; category = null; icon = null; desc = null
                }
                "icon" -> if (icon == null) icon = a.getValue("src")?.takeIf { it.startsWith("http") }
            }
        }
        override fun characters(ch: CharArray, s: Int, len: Int) { text.append(ch, s, len) }
        override fun endElement(uri: String?, local: String?, q: String) {
            when (q) {
                "display-name" -> if (name.isEmpty()) name = text.toString().trim()
                "channel" -> names[id] = GuideChannel(id, cleanChannel(name), icon)
                "title" -> title = text.toString().trim()
                "category" -> if (category == null) category = text.toString().trim()
                "desc" -> desc = text.toString().trim().take(260)
                "programme" -> {
                    if (icon?.contains("united.cloud") == true) eonChannels += id
                    if (keep && title.isNotEmpty()) programs += GuideProgram(id, start, stop, title, category, icon, desc?.ifBlank { null })
                }
            }
        }
    }
    SAXParserFactory.newInstance().newSAXParser().parse(input, handler)
    val adult = programs.filter { ADULT.containsMatchIn(it.title) }.map { it.channel }.toHashSet()
    val channels = names.values.filter { it.id in eonChannels && it.id !in adult && !ADULT.containsMatchIn(it.name) }.distinctBy { normalizeChannel(it.name) }
    val ids = channels.map { it.id }.toHashSet()
    return TvGuide(channels, programs.filter { it.channel in ids })
}

/** "20261219130000 +0100" -> ms. */
internal fun xmltvTime(s: String?): Long {
    if (s == null || s.length < 14) return 0
    fun n(a: Int, b: Int) = s.substring(a, b).toInt()
    val local = java.time.LocalDateTime.of(n(0, 4), n(4, 6), n(6, 8), n(8, 10), n(10, 12), n(12, 14))
    val offset = s.substring(14).trim().ifBlank { "+0000" }
    return local.toInstant(java.time.ZoneOffset.of(offset)).toEpochMilli()
}

/** Redosled kanala bez istorije gledanja: najgledaniji domaci prvi, ostali azbucno. */
private val POPULAR = listOf(
    "rts1", "rts2", "rts3", "pink", "prva", "b92", "novas", "n1", "happy", "insajdertv", "euronewsserbia", "k1", "superstartv",
    "arenasport1", "arenasport2", "arenasport3", "arenapremium1", "arenapremium2", "eurosport1", "eurosport2",
    "hbo", "cinemax", "cinestartv1", "cinestartvaction", "star", "starmovies", "scifi", "discoverychannel", "nationalgeographic", "history",
)

private fun hm(t: Long): String = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString().take(5)

internal fun liveItem(c: GuideChannel, p: GuideProgram?, at: Long, tvApp: Provider?, prefix: String = "tv"): ContentItem {
    val running = p != null && at >= p.start
    return ContentItem(
        id = "$prefix:${c.id}",
        title = p?.title ?: c.name,
        type = ContentType.CHANNEL,
        year = null,
        origin = tvApp ?: Providers.UNKNOWN,
        source = tvApp,
        imageUrl = p?.image,
        subtitle = if (p == null) c.name else "${c.name} • ${hm(p.start)}–${hm(p.stop)}",
        progress = if (running) ((at - p!!.start).toFloat() / (p.stop - p.start)).coerceIn(0f, 1f) else null,
        remainingMinutes = if (running) ((p!!.stop - at) / 60_000L).toInt() else null,
        genre = p?.category,
        description = p?.description,
        channelId = c.id,
        logoUrl = c.logo,
    )
}

private val SPORT = Regex("sport|fudbal|košarka|tenis|odbojka|rukomet|boks|skijanj|hokej|moto|atletik", RegexOption.IGNORE_CASE)
private val FILM = Regex("\\bfilm|akcija|akcioni|komedija|drama|triler|horor|misterija|avantura|fantastika|vestern|ratni", RegexOption.IGNORE_CASE)
private val FILM_CHANNEL = Regex("hbo|cinemax|cinestar|cinemania|film|movie|kino|star|amc|diva|pink (action|comedy|thriller|horror|western|romance|family|classic|premium|crime|sci)", RegexOption.IGNORE_CASE)

internal fun liveFeed(g: TvGuide, at: Long, tvApp: Provider?, recent: List<String>, favorites: Set<String>): MediaFeed {
    val byId = g.channels.associateBy { it.id }
    fun rank(c: GuideChannel) = POPULAR.indexOf(normalizeChannel(c.name)).let { if (it < 0) POPULAR.size else it }
    val ordered = g.channels.sortedWith(compareBy({ it.id !in favorites }, { rank(it) }, { it.name.lowercase() }))
    val live = ordered.mapNotNull { c -> g.now(c.id, at)?.let { c to it } }
    val sport = live.filter { (_, p) -> SPORT.containsMatchIn(p.category.orEmpty()) }
    val movies = live.filter { (c, p) -> FILM.containsMatchIn(p.category.orEmpty()) && FILM_CHANNEL.containsMatchIn(c.name) }
    val soon = ordered.mapNotNull { c -> g.next(c.id, at)?.takeIf { it.start - at < 60 * 60_000L }?.let { c to it } }.take(30).sortedBy { it.second.start }
    val watched = recent.mapNotNull { byId[it] }
    fun shelf(key: String, list: List<Pair<GuideChannel, GuideProgram?>>) = Shelf(key, list.map { (c, p) -> liveItem(c, p, at, tvApp, key) })
    return MediaFeed(
        channels = listOf(
            shelf("now", live.take(30)),
            shelf("recent", watched.map { it to g.now(it.id, at) }),
            Shelf("channels", ordered.map { liveItem(it, g.now(it.id, at), at, tvApp, "channels") }, logos = true),
            shelf("sport", sport.take(24)),
            shelf("movies", movies.take(24)),
            shelf("soon", soon),
        ).filter { it.items.isNotEmpty() },
    )
}

private object GuideJson {
    fun write(g: TvGuide): JSONObject = JSONObject()
        .put("c", JSONArray(g.channels.map { JSONArray(listOf(it.id, it.name, it.logo ?: "")) }))
        .put("p", JSONArray(g.byChannel.values.flatten().map { JSONArray(listOf(it.channel, it.start, it.stop, it.title, it.category ?: "", it.image ?: "", it.description ?: "")) }))

    fun read(o: JSONObject): TvGuide {
        val c = o.getJSONArray("c")
        val p = o.getJSONArray("p")
        fun JSONArray.s(i: Int) = optString(i).ifBlank { null }
        return TvGuide(
            (0 until c.length()).map { c.getJSONArray(it) }.map { GuideChannel(it.getString(0), it.getString(1), it.s(2)) },
            (0 until p.length()).map { p.getJSONArray(it) }.map { GuideProgram(it.getString(0), it.getLong(1), it.getLong(2), it.getString(3), it.s(4), it.s(5), it.s(6)) },
        )
    }
}
