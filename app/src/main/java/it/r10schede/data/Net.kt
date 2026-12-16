package it.r10schede.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Richieste HTTP essenziali. Da chiamare fuori dal thread principale. */
object Net {
    private const val USER_AGENT = "PhotoSupport/1.0 (app personale per fotografia)"

    fun get(url: String): String = request(url, null)

    fun postForm(url: String, field: String, value: String): String =
        request(url, field + "=" + URLEncoder.encode(value, "UTF-8"))

    private fun request(url: String, form: String?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 40_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            if (form != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                c.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
