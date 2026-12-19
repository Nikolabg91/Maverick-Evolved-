package com.maverick.launcher.data

import android.content.Context
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ADB veza launchera sa samim TV-om (127.0.0.1:5555, mrezni ADB mora biti ukljucen).
 * Prvi put TV prikaze "Dozvoliti otklanjanje gresaka?" -> korisnik potvrdi "Uvek dozvoli".
 * Koristi se za: citanje kanala/Watch Next drugih aplikacija, iskljucivanje sistemskog launchera,
 * postavljanje podrazumevanog launchera i vracanje prethodnog stanja.
 */
class LocalAdb private constructor(context: Context) {
    private val dir = File(context.filesDir, "adb")
    private val lock = Mutex()

    /** null = jos nije probano, true = radi, false = nije dostupno / nije dozvoljeno. */
    @Volatile var available: Boolean? = null
        private set

    private fun keyPair(): AdbKeyPair {
        val priv = File(dir, "adbkey")
        val pub = File(dir, "adbkey.pub")
        if (!priv.exists() || !pub.exists()) {
            dir.mkdirs()
            AdbKeyPair.generate(priv, pub)
        }
        return AdbKeyPair.read(priv, pub)
    }

    /** Brza provera (bez cekanja): da li uopste nesto slusa na 127.0.0.1:5555 (mrezni debug ukljucen). */
    fun portOpen(): Boolean = runCatching {
        java.net.Socket().use { it.connect(java.net.InetSocketAddress("127.0.0.1", 5555), 700) }
        true
    }.getOrDefault(false)

    /** Izvrsi shell komandu kao "shell" korisnik. Baca izuzetak ako ADB nije dostupan ili komanda ne uspe. */
    suspend fun shell(command: String): String = withContext(Dispatchers.IO) {
        // Mrezni debug iskljucen: odmah greska, bez cekanja na timeout veze.
        if (dadb == null && !portOpen()) {
            available = false
            DebugLog.log("adb", "port 5555 closed (network debugging off): ${command.take(100)}")
            throw AdbOffException()
        }
        lock.withLock {
            try {
                // Jedna veza se cuva i ponovo koristi (otvaranje veze je najsporiji deo).
                val r = try {
                    connection().shell(command)
                } catch (e: Exception) {
                    // Veza je pukla (npr. TV se probudio) -> jednom probaj iz pocetka.
                    close()
                    connection().shell(command)
                }
                available = true
                if (r.exitCode != 0) {
                    DebugLog.log("adb", "exit ${r.exitCode}: ${command.take(140)} -> ${r.allOutput.trim().take(300)}")
                    throw IllegalStateException(r.allOutput.trim().ifBlank { "exit ${r.exitCode}" })
                }
                if (!command.startsWith("content query")) DebugLog.log("adb", "ok: ${command.take(140)}")
                r.output
            } catch (e: IllegalStateException) {
                throw e

            } catch (e: Exception) {
                close()
                available = false
                DebugLog.log("adb", "connection failed: ${command.take(100)}", e)
                throw IllegalStateException("ADB: ${e.message ?: e.javaClass.simpleName}", e)
            }
        }
    }

    private var dadb: Dadb? = null

    // Dugacak timeout: prvi put korisnik mora da potvrdi dijalog na TV-u.
    private fun connection(): Dadb =
        dadb ?: Dadb.create("127.0.0.1", 5555, keyPair(), 4_000, 30_000).also { dadb = it }

    /** Posebna veza za dugotrajan pomocni proces (ne blokira [shell]). Zove se van glavne niti. */
    fun newConnection(timeoutMs: Int): Dadb = Dadb.create("127.0.0.1", 5555, keyPair(), 4_000, timeoutMs)

    private fun close() {
        runCatching { dadb?.close() }
        dadb = null
    }

    /** Instalira APK preko lokalnog ADB-a (bez potvrde korisnika). Za azuriranje samog Mavericka proces se gasi usred poziva. */
    suspend fun install(file: java.io.File) = withContext(Dispatchers.IO) {
        lock.withLock { connection().install(file, "-r") }
    }

    /** Kao [shell], ali bez izuzetka. Ako ADB vec nije dostupan, ne pokusava ponovo (da ne kosi vreme). */
    suspend fun shellOrNull(command: String): String? =
        if (available == false && System.currentTimeMillis() - lastFail < 60_000) null
        else runCatching { shell(command) }.onFailure { lastFail = System.currentTimeMillis() }.getOrNull()

    private var lastFail = 0L

    companion object {
        @Volatile private var instance: LocalAdb? = null
        fun get(context: Context): LocalAdb =
            instance ?: synchronized(this) { instance ?: LocalAdb(context.applicationContext).also { instance = it } }

        /** Parsira izlaz `content query` ("Row: 0 a=1, b=x, ...") u listu mapa. */
        fun parseContentRows(output: String): List<Map<String, String?>> {
            val keySplit = Regex(", (?=[a-z_0-9]+=)")
            return output.lineSequence()
                .filter { it.startsWith("Row: ") }
                .map { line ->
                    line.substringAfter(' ').substringAfter(' ')
                        .split(keySplit)
                        .associate { kv ->
                            val k = kv.substringBefore('=')
                            val v = kv.substringAfter('=', "")
                            k to v.takeUnless { it == "NULL" }
                        }
                }
                .toList()
        }
    }
}

/** Mrezni debug (ADB, port 5555) nije ukljucen na TV-u. */
class AdbOffException : Exception("ADB: network debugging is off")
