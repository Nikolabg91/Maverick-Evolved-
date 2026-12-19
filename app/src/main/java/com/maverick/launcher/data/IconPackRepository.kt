package com.maverick.launcher.data

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPack(val packageName: String, val label: String)

/** Icon pack-ovi u ADW/Nova/Go formatu (appfilter.xml). */
class IconPackRepository(private val context: Context) {
    private val pm = context.packageManager
    private var loadedPack: String? = null
    private var mapping: Map<String, String> = emptyMap()

    fun installedPacks(): List<IconPack> = ACTIONS
        .flatMap { pm.queryIntentActivities(Intent(it), 0) }
        .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
        .distinctBy { it.first }
        .map { IconPack(it.first, it.second) }
        .sortedBy { it.label.lowercase() }

    /** Ikonica iz paketa za datu aktivnost, ili null (koristi se originalna). */
    fun iconFor(pack: String, packageName: String, activityName: String): Drawable? = runCatching {
        if (loadedPack != pack) {
            mapping = parseAppFilter(pack)
            loadedPack = pack
        }
        val name = mapping["ComponentInfo{$packageName/$activityName}"] ?: return null
        val res = pm.getResourcesForApplication(pack)
        val id = res.getIdentifier(name, "drawable", pack)
        if (id == 0) null else res.getDrawable(id, null)
    }.getOrNull()

    private fun parseAppFilter(pack: String): Map<String, String> {
        val res = pm.getResourcesForApplication(pack)
        val xmlId = res.getIdentifier("appfilter", "xml", pack)
        val parser: XmlPullParser = if (xmlId != 0) {
            res.getXml(xmlId)
        } else {
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(res.assets.open("appfilter.xml"), "UTF-8") }
        }
        val map = HashMap<String, String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && drawable != null) map[component] = drawable
            }
        }
        return map
    }

    private companion object {
        val ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME",
        )
    }
}