package hu.vasvaralja.botadmin

import org.json.JSONObject
import java.net.CookieHandler
import java.net.CookieManager
import java.net.HttpURLConnection
import java.net.URL

/** A bot /admin/api végpontjait hívja (süti alapú belépés, ugyanaz, mint a weboldalnál). */
object Api {
    var base: String = ""
    private val cookies = CookieManager().also { CookieHandler.setDefault(it) }

    fun clearCookies() { cookies.cookieStore.removeAll() }

    fun call(path: String, body: JSONObject? = null): JSONObject {
        val c = URL(base.trim().trimEnd('/') + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 45000
        if (body != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-admin", "1")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val stream = if (code >= 400) c.errorStream else c.inputStream
        val txt = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
        val j = try { JSONObject(txt) } catch (e: Exception) { JSONObject() }
        j.put("_k", code)
        return j
    }
}
