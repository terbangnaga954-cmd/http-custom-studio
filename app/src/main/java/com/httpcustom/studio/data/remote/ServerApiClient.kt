package com.httpcustom.studio.data.remote

import com.httpcustom.studio.domain.model.VpnServer
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class ServerApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchFromUrl(url: String, retries: Int = 2): List<VpnServer> {
        var attempt = 0
        while (attempt <= retries) {
            try {
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    return if (body.trimStart().startsWith("[")) parseJson(body) else parseCsv(body)
                }
            } catch (e: Exception) {
                attempt++
                if (attempt > retries) throw e
                delay(600L * attempt)
            }
        }
        return emptyList()
    }

    private fun parseJson(json: String): List<VpnServer> {
        val array = JSONArray(json)
        return List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val ip = obj.optString("ip")
            val port = obj.optInt("port", 443)
            VpnServer(
                id = "$ip:$port",
                countryName = obj.optString("country", "Unknown"),
                countryCode = obj.optString("countryCode", "UN"),
                ip = ip,
                port = port,
                protocol = obj.optString("protocol", "TCP").uppercase(),
                speedMbps = obj.optDouble("speedMbps", 0.0),
                pingMs = obj.optLong("pingMs", -1L)
            )
        }
    }

    private fun parseCsv(csv: String): List<VpnServer> {
        return csv.lineSequence()
            .drop(1)
            .map { it.split(",") }
            .filter { it.size >= 5 }
            .map { cols ->
                val ip = cols[0].trim()
                val port = cols[1].trim().toIntOrNull() ?: 443
                VpnServer(
                    id = "$ip:$port",
                    countryName = cols[2].trim(),
                    countryCode = cols[3].trim(),
                    ip = ip,
                    port = port,
                    protocol = cols[4].trim().uppercase(),
                    speedMbps = cols.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 0.0,
                    pingMs = -1L
                )
            }
            .toList()
    }
}
