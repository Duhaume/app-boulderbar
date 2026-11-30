package io.github.duhaume.kletterkarte.data

import android.content.Context
import io.github.duhaume.kletterkarte.core.Calc
import io.github.duhaume.kletterkarte.core.Category
import io.github.duhaume.kletterkarte.core.Duration
import io.github.duhaume.kletterkarte.core.GymOverride
import io.github.duhaume.kletterkarte.core.Region
import io.github.duhaume.kletterkarte.core.Settings
import io.github.duhaume.kletterkarte.core.Visit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Réglages + historique des séances, persistés en JSON dans les SharedPreferences. */
class Repo private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("kletterkarte", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<Settings> = _settings

    private val _visits = MutableStateFlow(readVisits())
    val visits: StateFlow<List<Visit>> = _visits

    @Synchronized
    fun updateSettings(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY_SETTINGS, settingsToJson(next).toString()).apply()
    }

    /** Ajoute une séance au tarif actuel. Retourne null si ignorée (déjà comptée aujourd'hui). */
    @Synchronized
    fun addVisit(gymId: String?, auto: Boolean, now: LocalDateTime = LocalDateTime.now()): Visit? {
        val s = _settings.value
        if (auto && !Calc.shouldCountAuto(s, _visits.value, now)) return null
        val visit = Visit(now.withNano(0), gymId, Calc.currentPrice(s, now), auto)
        saveVisits(_visits.value + visit)
        return visit
    }

    @Synchronized
    fun deleteVisit(visit: Visit) = saveVisits(_visits.value - visit)

    private fun saveVisits(list: List<Visit>) {
        val sorted = list.sortedBy { it.time }
        _visits.value = sorted
        val arr = JSONArray()
        sorted.forEach { v ->
            arr.put(JSONObject().apply {
                put("time", v.time.toString())
                put("gym", v.gymId ?: JSONObject.NULL)
                put("price", v.price)
                put("auto", v.auto)
            })
        }
        prefs.edit().putString(KEY_VISITS, arr.toString()).apply()
    }

    private fun readVisits(): List<Visit> {
        val raw = prefs.getString(KEY_VISITS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Visit(
                    LocalDateTime.parse(o.getString("time")),
                    if (o.isNull("gym")) null else o.getString("gym"),
                    o.getDouble("price"),
                    o.optBoolean("auto"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readSettings(): Settings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return Settings()
        return runCatching { settingsFromJson(JSONObject(raw)) }.getOrDefault(Settings())
    }

    companion object {
        private const val KEY_SETTINGS = "settings"
        private const val KEY_VISITS = "visits"

        @Volatile private var instance: Repo? = null

        fun get(context: Context): Repo = instance ?: synchronized(this) {
            instance ?: Repo(context.applicationContext).also { instance = it }
        }

        private fun JSONObject.optDoubleOrNull(key: String): Double? =
            if (has(key) && !isNull(key)) getDouble(key) else null

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) getString(key) else null

        fun settingsToJson(s: Settings) = JSONObject().apply {
            put("trackedGyms", JSONArray(s.trackedGyms.toList()))
            put("region", s.region.name)
            put("category", s.category.name)
            put("priceNormal", s.priceNormal ?: JSONObject.NULL)
            put("priceHappy", s.priceHappy ?: JSONObject.NULL)
            put("happyUntil", s.happyUntil.toString())
            put("duration", s.duration.name)
            put("cardStart", s.cardStart?.toString() ?: JSONObject.NULL)
            put("cardPrice", s.cardPrice ?: JSONObject.NULL)
            put("cardEnd", s.cardEnd?.toString() ?: JSONObject.NULL)
            put("autoCount", s.autoCount)
            put("radius", s.radius)
            put("onePerDay", s.onePerDay)
            put("notifyTime", s.notifyTime.toString())
            put("overrides", JSONObject().apply {
                s.overrides.forEach { (id, o) ->
                    put(id, JSONObject().apply {
                        put("lat", o.latitude)
                        put("lon", o.longitude)
                        put("radius", o.radius ?: JSONObject.NULL)
                    })
                }
            })
        }

        fun settingsFromJson(j: JSONObject): Settings {
            val d = Settings()
            val tracked = j.optJSONArray("trackedGyms")
            val ov = j.optJSONObject("overrides")
            return Settings(
                trackedGyms = tracked?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: d.trackedGyms,
                region = runCatching { Region.valueOf(j.getString("region")) }.getOrDefault(d.region),
                category = runCatching { Category.valueOf(j.getString("category")) }.getOrDefault(d.category),
                priceNormal = j.optDoubleOrNull("priceNormal"),
                priceHappy = j.optDoubleOrNull("priceHappy"),
                happyUntil = j.optStringOrNull("happyUntil")?.let(LocalTime::parse) ?: d.happyUntil,
                duration = runCatching { Duration.valueOf(j.getString("duration")) }.getOrDefault(d.duration),
                cardStart = j.optStringOrNull("cardStart")?.let(LocalDate::parse),
                cardPrice = j.optDoubleOrNull("cardPrice"),
                cardEnd = j.optStringOrNull("cardEnd")?.let(LocalDate::parse),
                autoCount = j.optBoolean("autoCount", d.autoCount),
                radius = j.optInt("radius", d.radius),
                onePerDay = j.optBoolean("onePerDay", d.onePerDay),
                notifyTime = j.optStringOrNull("notifyTime")?.let(LocalTime::parse) ?: d.notifyTime,
                overrides = ov?.keys()?.asSequence()?.associateWith { id ->
                    val o = ov.getJSONObject(id)
                    GymOverride(
                        o.getDouble("lat"),
                        o.getDouble("lon"),
                        if (o.isNull("radius")) null else o.getInt("radius"),
                    )
                } ?: emptyMap(),
            )
        }
    }
}
