package com.maverick.launcher.data

import android.content.Context
import dadb.AdbShellPacket
import dadb.AdbShellStream
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

/**
 * Brzo citanje ekrana druge aplikacije (stotinak ms) preko [ScreenDump]; ako on ne moze da krene, obican uiautomator.
 * Otvara se na prvo citanje, a [close] gasi i pomocni proces.
 */
class ScreenReader(private val context: Context) {
    private val adb = LocalAdb.get(context)
    private var dadb: Dadb? = null
    private var stream: AdbShellStream? = null
    private var broken = false
    private val pending = ByteArrayOutputStream()

    /** Ekran kao niz `<node .../>`; null ako nista ne moze da se procita. */
    suspend fun read(): String? = withContext(Dispatchers.IO) {
        if (!broken) runCatching { ask("") }
            .onFailure { broken = true; DebugLog.log("screen", "fast reader failed", it); close() }
            .getOrNull()?.let { return@withContext it }
        adb.shellOrNull("uiautomator dump $DUMP >/dev/null 2>&1; cat $DUMP 2>/dev/null; rm -f $DUMP")
    }

    /** Pritisne taster kao sa daljinskog. */
    suspend fun key(code: Int) = withContext(Dispatchers.IO) {
        if (broken || runCatching { ask("$code") }.isFailure) adb.shellOrNull("input keyevent $code")
        Unit
    }

    /** Prazan red = procitaj ekran, broj = pritisni taster. */
    @Synchronized private fun ask(command: String): String {
        val s = stream ?: run {
            val d = adb.newConnection(TIMEOUT_MS).also { dadb = it }
            d.openShell("CLASSPATH=${context.applicationInfo.sourceDir} exec app_process /system/bin com.maverick.launcher.data.ScreenDump").also {
                stream = it
                pending.reset()
                check(line(it) == "READY") { "not ready" }
            }
        }
        s.write("$command\n")
        return line(s)
    }

    private fun line(s: AdbShellStream): String {
        while (true) {
            val all = pending.toByteArray()
            val end = all.indexOf('\n'.code.toByte())
            if (end >= 0) {
                pending.reset()
                pending.write(all, end + 1, all.size - end - 1)
                return String(all, 0, end).trimEnd('\r')
            }
            when (val p = s.read()) {
                is AdbShellPacket.StdOut -> pending.write(p.payload)
                is AdbShellPacket.Exit -> error("exited")
                else -> Unit
            }
        }
    }

    /** Zove se i sa glavne niti (kraj ili prekid posla), a mreza tamo nije dozvoljena. */
    fun close() {
        val s = stream
        val d = dadb
        stream = null
        dadb = null
        if (s != null || d != null) thread { runCatching { s?.close() }; runCatching { d?.close() } }
    }

    private companion object {
        const val DUMP = "/data/local/tmp/maverick_ui.xml"
        const val TIMEOUT_MS = 5_000
    }
}
