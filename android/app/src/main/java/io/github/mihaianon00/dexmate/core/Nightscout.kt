package io.github.mihaianon00.dexmate.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** One sensor reading: time (epoch ms), value in mg/dL, Nightscout trend direction. */
data class Sgv(val timeMs: Long, val mgdl: Double, val direction: String?)

sealed interface FetchError {
    data object NoUrl : FetchError
    data object InsecureUrl : FetchError
    data object AccessDenied : FetchError
    data class Http(val code: Int) : FetchError
    data object NoReadings : FetchError
    data object BadResponse : FetchError
    data object Network : FetchError
}

sealed interface FetchResult {
    /** [entries] newest first; [secretRejected]: the saved secret was refused and the site was read publicly. */
    data class Ok(val entries: List<Sgv>, val secretRejected: Boolean) : FetchResult
    data class Failed(val error: FetchError) : FetchResult
}

/** Trim spaces and trailing slashes, add https:// when no scheme was typed; null when empty. */
fun normalizeUrl(raw: String): String? {
    val url = raw.trim().trimEnd('/')
    if (url.isEmpty()) return null
    return if ("://" in url) url else "https://$url"
}

fun sha1Hex(text: String): String =
    MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

/** Newest minus previous reading, mg/dL; null with fewer than two readings. */
fun deltaMgdl(entries: List<Sgv>): Double? =
    if (entries.size < 2) null else entries[0].mgdl - entries[1].mgdl

private val ACCESS_TOKEN = Regex(".+-[0-9a-f]{16}")
private const val COUNT = 6
private const val CONNECT_TIMEOUT_MS = 5_000
private const val READ_TIMEOUT_MS = 15_000

/**
 * Reads the latest readings from Nightscout (port of DexMate.py get_nightscout_reading).
 * A wrong secret on a publicly readable site falls back to public read instead of failing.
 * Never logs or returns the URL or the secret.
 */
class NightscoutClient(private val allowHttpForTests: Boolean = false) {

    fun fetch(url: String, secret: String?, secretRejectedBefore: Boolean): FetchResult {
        val base = normalizeUrl(url) ?: return FetchResult.Failed(FetchError.NoUrl)
        if (!allowHttpForTests && !base.startsWith("https://", ignoreCase = true)) {
            return FetchResult.Failed(FetchError.InsecureUrl)
        }
        val key = secret?.trim().orEmpty()
        val useSecret = key.isNotEmpty() && !secretRejectedBefore
        return try {
            var response = get(base, if (useSecret) key else null)
            var rejected = secretRejectedBefore
            if (response.code == 401 && useSecret) {
                // Nightscout refuses a wrong secret even on a site anyone may read: retry without it
                response = get(base, null)
                if (response.code in 200..299) rejected = true
            }
            when {
                response.code == 401 -> FetchResult.Failed(FetchError.AccessDenied)
                response.code !in 200..299 -> FetchResult.Failed(FetchError.Http(response.code))
                else -> parse(response.body, rejected)
            }
        } catch (e: IOException) {
            FetchResult.Failed(FetchError.Network)
        }
    }

    private class Response(val code: Int, val body: String)

    private fun get(base: String, secret: String?): Response {
        val token = secret?.takeIf { ACCESS_TOKEN.matches(it) }
        var spec = "$base/api/v1/entries/sgv.json?count=$COUNT"
        if (token != null) spec += "&token=" + URLEncoder.encode(token, "UTF-8")
        val conn = URL(spec).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/json")
            if (secret != null && token == null) conn.setRequestProperty("api-secret", sha1Hex(secret))
            val code = conn.responseCode
            val body = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            return Response(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(body: String, rejected: Boolean): FetchResult {
        val array = try {
            Json.parseToJsonElement(body) as? JsonArray
        } catch (e: SerializationException) {
            null
        } ?: return FetchResult.Failed(FetchError.BadResponse)
        // sgv entries only: calibration records without "sgv" once showed up as a false low
        val entries = array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val sgv = (obj["sgv"] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            val date = (obj["date"] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            val direction = (obj["direction"] as? JsonPrimitive)?.contentOrNull
            Sgv(date.toLong(), sgv, direction)
        }.sortedByDescending { it.timeMs }
        return if (entries.isEmpty()) FetchResult.Failed(FetchError.NoReadings) else FetchResult.Ok(entries, rejected)
    }
}
