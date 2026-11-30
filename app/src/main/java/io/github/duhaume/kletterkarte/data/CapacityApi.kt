package io.github.duhaume.kletterkarte.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Affluence publique de boulderbar.net (en %). */
object CapacityApi {
    private const val URL_BASE = "https://boulderbar.net/wp-json/boulderbar/v1/capacity?locations="

    suspend fun fetch(ids: Collection<String>): Map<String, Int> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyMap()
        val conn = URL(URL_BASE + ids.joinToString(",")).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("Accept", "application/json")
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val data = JSONObject(body).getJSONArray("data")
            (0 until data.length()).associate { i ->
                val o = data.getJSONObject(i)
                o.getString("id") to o.optInt("capacity", 0)
            }
        } finally {
            conn.disconnect()
        }
    }
}
