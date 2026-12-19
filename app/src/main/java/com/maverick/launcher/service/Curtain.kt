package com.maverick.launcher.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import coil.load
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.DebugLog
import com.maverick.launcher.data.LocalAdb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * "Zavesa": slika i naziv sadrzaja preko celog ekrana dok se druga aplikacija (EON, Stremio, SmartTube) pokrece
 * iza nje. Sklanja se kad krene zvuk, pa se meniji te aplikacije ne vide. Ne prima fokus: tasteri (Back) idu
 * aplikaciji. Ako zvuk ne krene do isteka vremena, sklanja se sama da korisnik vidi sta aplikacija trazi.
 */
object Curtain {
    private val scope: CoroutineScope = MainScope()
    private var view: View? = null
    private var owner: WindowManager? = null
    private var watch: Job? = null

    /** true = zvuk jos ne sklanja zavesu (TV aplikacija prvo pusti poslednji kanal, pa tek onda trazeni). */
    @Volatile var hold = false

    /** Dozvola "prikaz preko drugih aplikacija"; bez nje se probava preko lokalnog ADB-a, jednom po pokretanju. */
    private suspend fun allowed(context: Context): Boolean {
        if (Settings.canDrawOverlays(context)) return true
        if (!asked) {
            asked = true
            LocalAdb.get(context).shellOrNull("appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow")
        }
        return Settings.canDrawOverlays(context)
    }
    private var asked = false

    /** Pokazi zavesu. Ako dozvole nema, samo se ne prikaze (aplikacija se otvara kao i do sada). */
    suspend fun show(context: Context, item: ContentItem, message: String, timeoutMs: Long, hold: Boolean = false) {
        remove()
        val app = context.applicationContext
        if (!allowed(app)) { DebugLog.log("curtain", "no overlay permission"); return }
        val wm = app.getSystemService(WindowManager::class.java)
        val v = build(app, item, message)
        // Bez FLAG_NOT_TOUCHABLE: takvim prozorima Android 12+ spusti neprovidnost na 80% i aplikacija se vidi kroz zavesu.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT,
        )
        if (runCatching { wm.addView(v, params) }.onFailure { DebugLog.log("curtain", "addView failed", it) }.isFailure) return
        view = v
        owner = wm
        this.hold = hold
        v.alpha = 0f
        v.animate().alpha(1f).setDuration(180).start()
        watch = scope.launch(Dispatchers.Main) {
            val audio = app.getSystemService(AudioManager::class.java)
            if (this@Curtain.hold) {
                val until = System.currentTimeMillis() + HOLD_MS
                while (this@Curtain.hold && System.currentTimeMillis() < until) delay(50)
            }
            val start = System.currentTimeMillis()
            // Zvuk koji vec traje je od pre (prethodna aplikacija ili kanal): sacekaj da stane, najvise 1,2 s.
            while (audio.isMusicActive && System.currentTimeMillis() - start < 1_200) delay(50)
            var playing = 0
            while (System.currentTimeMillis() - start < timeoutMs && playing < 4) {
                delay(100)
                playing = if (audio.isMusicActive) playing + 1 else 0
            }
            DebugLog.log("curtain", "'${item.title}': ${if (playing >= 4) "playing" else "timeout"} after ${System.currentTimeMillis() - start} ms")
            hide()
        }
    }

    private const val HOLD_MS = 60_000L

    fun hide() {
        hold = false
        watch?.cancel()
        watch = null
        view?.animate()?.alpha(0f)?.setDuration(260)?.withEndAction { remove() }?.start()
    }

    private fun remove() {
        watch?.cancel()
        watch = null
        view?.let { v -> runCatching { owner?.removeViewImmediate(v) } }
        view = null
        owner = null
    }

    @SuppressLint("SetTextI18n")
    private fun build(c: Context, item: ContentItem, message: String): View {
        val d = c.resources.displayMetrics.density
        fun px(dp: Int) = (dp * d).toInt()
        return FrameLayout(c).apply {
            setBackgroundColor(0xFF0E0B08.toInt())
            addView(ImageView(c).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.55f
                load(item.imageUrl)
            }, FrameLayout.LayoutParams(-1, -1))
            addView(View(c).apply {
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xF00E0B08.toInt(), 0x400E0B08))
            }, FrameLayout.LayoutParams(-1, -1))
            addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(c).apply { text = item.title; setTextColor(Color.WHITE); textSize = 34f; maxLines = 2; typeface = android.graphics.Typeface.DEFAULT_BOLD })
                item.subtitle?.let { s -> addView(TextView(c).apply { text = s; setTextColor(0xB3FFFFFF.toInt()); textSize = 16f; setPadding(0, px(6), 0, 0) }) }
                addView(LinearLayout(c).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, px(22), 0, 0)
                    addView(ProgressBar(c).apply { indeterminateTintList = android.content.res.ColorStateList.valueOf(0xFFF2A94B.toInt()) }, LinearLayout.LayoutParams(px(26), px(26)))
                    addView(TextView(c).apply { text = message; setTextColor(0xCCFFFFFF.toInt()); textSize = 14f; setPadding(px(12), 0, 0, 0) })
                })
            }, FrameLayout.LayoutParams(px(520), -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = px(64); bottomMargin = px(64) })
        }
    }
}
