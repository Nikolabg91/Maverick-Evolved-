package com.maverick.launcher.data

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.sync.withLock

data class TvChannel(
    val id: Long,
    val name: String,
    val packageName: String,
    val programs: List<ContentItem>,
) {
    /** Najcesci tip programa na kanalu (za rasporedjivanje po tabovima). */
    val dominantType: ContentType
        get() = programs.groupingBy { it.type }.eachCount().maxByOrNull { it.value }?.key ?: ContentType.VIDEO

    /** Kanal tipa "Continue Watching" / "History" (ide u red "Nastavi da gledas"). */
    val isContinue: Boolean
        get() = CONTINUE_NAMES.any { name.contains(it, ignoreCase = true) }

    companion object {
        private val CONTINUE_NAMES = listOf("continue", "history", "nastavi", "istorija", "resume", "watch next")
    }
}

/**
 * Android TV "Watch Next" i preview kanali koje aplikacije objavljuju sistemu
 * (SmartTube, Stremio, Prime Video, Max, Spotify...).
 * Obicna aplikacija preko TvProvider-a vidi samo svoje redove, zato se, kad je dozvoljeno,
 * isti upiti izvrsavaju preko lokalnog ADB-a ("shell" korisnik vidi sve).
 */
class TvProviderSource(private val context: Context, private val adb: LocalAdb) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    private data class Snapshot(val time: Long, val watchNext: List<ContentItem>, val channels: List<TvChannel>)
    private var snapshot: Snapshot? = null
    private val lock = kotlinx.coroutines.sync.Mutex()

    /** Isti podaci se koriste za sve tabove, muziku i pretragu: cita se najvise jednom u [MAX_AGE_MS]. */
    private suspend fun snapshot(labels: Map<String, String>): Snapshot = lock.withLock {
        snapshot?.takeIf { System.currentTimeMillis() - it.time < MAX_AGE_MS }?.let { return it }
        Snapshot(System.currentTimeMillis(), readWatchNext(labels), readChannels(labels)).also { snapshot = it }
    }

    /** Sledece citanje ide iznova (npr. posle povratka iz aplikacije). */
    fun invalidate() { snapshot = null }

    suspend fun watchNext(labels: Map<String, String>): List<ContentItem> = snapshot(labels).watchNext

    suspend fun channels(labels: Map<String, String>): List<TvChannel> = snapshot(labels).channels

    private suspend fun readWatchNext(labels: Map<String, String>): List<ContentItem> =
        rows(WATCH_NEXT_URI)
            .map { program(it, labels, "wn") to (it["last_engagement_time_utc_millis"]?.toLongOrNull() ?: 0L) }
            .sortedByDescending { it.second }
            .map { it.first }

    private suspend fun readChannels(labels: Map<String, String>): List<TvChannel> {
        val channels = rows(CHANNEL_URI).filter { it["type"] == "TYPE_PREVIEW" }
        if (channels.isEmpty()) return emptyList()
        val programs = rows(PREVIEW_URI)
            .groupBy({ it["channel_id"]?.toLongOrNull() ?: -1L }, { program(it, labels, "pp") })
        return channels.mapNotNull { ch ->
            val id = ch["_id"]?.toLongOrNull() ?: return@mapNotNull null
            val items = programs[id].orEmpty()
            if (items.isEmpty()) null else TvChannel(id, ch["display_name"].orEmpty(), ch["package_name"].orEmpty(), items)
        }
    }

    /** Svi redovi tabele: prvo direktno, a ako to vrati samo nase (ili nista) -> preko ADB-a. */
    private suspend fun rows(uri: Uri): List<Map<String, String?>> {
        val direct = queryDirect(uri)
        if (direct.any { it["package_name"] != context.packageName }) return direct
        val out = adb.shellOrNull("content query --uri $uri") ?: return direct
        return LocalAdb.parseContentRows(out)
    }

    private fun queryDirect(uri: Uri): List<Map<String, String?>> {
        if (!hasPermission()) return emptyList()
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add((0 until c.columnCount).associate { i ->
                            c.getColumnName(i) to runCatching { if (c.isNull(i)) null else c.getString(i) }.getOrNull()
                        })
                    }
                }
            }.orEmpty()
        } catch (e: SecurityException) {
            emptyList()
        } catch (e: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun program(r: Map<String, String?>, labels: Map<String, String>, prefix: String): ContentItem {
        val pkg = r["package_name"].orEmpty()
        val source = Providers.forPackage(pkg, labels[pkg])
        val type = when (r["type"]?.toIntOrNull()) {
            0 -> ContentType.MOVIE
            1, 2, 3 -> ContentType.SERIES
            6 -> ContentType.CHANNEL
            7, 8, 9, 10, 11 -> ContentType.MUSIC
            else -> ContentType.VIDEO
        }.let { if (source == Providers.SMARTTUBE || source == Providers.YOUTUBE) ContentType.VIDEO else it }
        val position = r["last_playback_position_millis"]?.toLongOrNull() ?: 0L
        val duration = r["duration_millis"]?.toLongOrNull() ?: 0L
        val season = r["season_display_number"]
        val episode = r["episode_display_number"]
        val episodeLabel = if (season != null && episode != null) "S${season.padStart(2, '0')}E${episode.padStart(2, '0')}" else null
        val intentUri = r["intent_uri"]
        val imdb = IMDB_REGEX.find(listOfNotNull(intentUri, r["internal_provider_id"], r["content_id"]).joinToString(" "))?.value
        val channelName = r["short_description"]?.split(Regex("\\s{2,}"))?.firstOrNull()?.trim()
        val hasProgress = duration > 0 && position > 0
        return ContentItem(
            id = "$prefix-$pkg-${r["_id"]}",
            title = r["title"].orEmpty(),
            type = type,
            year = r["release_date"]?.take(4)?.toIntOrNull()?.takeIf { it in 1900..2100 },
            // Ako je poznat IMDb, pravi original (Netflix, HBO...) se dopuni kasnije.
            origin = if (imdb != null) Providers.UNKNOWN else source,
            source = source,
            // Siroka slika (pozadina) ima prednost, karte su 16:9.
            imageUrl = r["thumbnail_uri"] ?: r["poster_art_uri"],
            subtitle = listOfNotNull(episodeLabel, r["episode_title"] ?: r["author"] ?: channelName).joinToString(" • ").ifBlank { null },
            progress = if (hasProgress) (position.toFloat() / duration).coerceIn(0f, 1f) else null,
            remainingMinutes = if (hasProgress) ((duration - position) / 60_000).toInt() else null,
            imdbId = imdb,
            launchUri = intentUri,
            launchPackage = pkg,
            genre = r["canonical_genre"]?.split(',')?.map { it.trim() }?.firstOrNull { it.isNotBlank() && it != "MOVIES" && it != "PREMIER" },
        )
    }

    companion object {
        private const val MAX_AGE_MS = 60_000L
        const val PERMISSION = "com.android.providers.tv.permission.READ_EPG_DATA"
        private val WATCH_NEXT_URI: Uri = Uri.parse("content://android.media.tv/watch_next_program")
        private val PREVIEW_URI: Uri = Uri.parse("content://android.media.tv/preview_program")
        private val CHANNEL_URI: Uri = Uri.parse("content://android.media.tv/channel")
        val IMDB_REGEX = Regex("tt\\d{6,9}")
    }
}
