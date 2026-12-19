package com.maverick.launcher.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Minimalni HTTP klijent (blokirajuci; zvati iz Dispatchers.IO). */
object Http {
    private const val USER_AGENT = "MaverickLauncher/0.1 (Android TV launcher)"

    fun get(url: String, accept: String = "application/json"): String = request(url, "GET", null, accept)

    fun postJson(url: String, body: JSONObject): String = request(url, "POST", body.toString(), "application/json")

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun request(url: String, method: String, body: String?, accept: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", accept)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            if (code !in 200..299) throw HttpException(code, url)
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

class HttpException(val code: Int, url: String) : Exception("HTTP $code: $url")
