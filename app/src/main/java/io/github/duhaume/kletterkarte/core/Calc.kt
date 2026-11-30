package io.github.duhaume.kletterkarte.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.round

/** Jours fériés autrichiens (fixes + dépendant de Pâques). */
object Holidays {
    fun easterSunday(year: Int): LocalDate {
        // Algorithme grégorien anonyme (Meeus/Jones/Butcher)
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    fun of(year: Int): Set<LocalDate> {
        val easter = easterSunday(year)
        val fixed = listOf(1 to 1, 1 to 6, 5 to 1, 8 to 15, 10 to 26, 11 to 1, 12 to 8, 12 to 25, 12 to 26)
            .map { (m, d) -> LocalDate.of(year, m, d) }
        val moving = listOf(1L, 39L, 50L, 60L).map { easter.plusDays(it) } // Ostermontag, Himmelfahrt, Pfingstmontag, Fronleichnam
        return (fixed + moving).toSet()
    }

    fun isHoliday(date: LocalDate): Boolean = date in of(date.year)
}

object Calc {
    private fun r2(x: Double) = round(x * 100) / 100
    private fun r1(x: Double) = round(x * 10) / 10

    fun officialSingle(s: Settings): Pair<Double, Double> = Prices.single.getValue(s.region).getValue(s.category)

    fun priceNormal(s: Settings) = s.priceNormal ?: officialSingle(s).first
    fun priceHappy(s: Settings) = s.priceHappy ?: officialSingle(s).second

    fun isHappyHour(s: Settings, now: LocalDateTime): Boolean =
        now.toLocalTime().isBefore(s.happyUntil) &&
            now.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) &&
            !Holidays.isHoliday(now.toLocalDate())

    fun currentPrice(s: Settings, now: LocalDateTime) = if (isHappyHour(s, now)) priceHappy(s) else priceNormal(s)

    fun officialCardPrice(s: Settings): Double? = Prices.abo.getValue(s.region).getValue(s.category)[s.duration]

    fun cardPrice(s: Settings): Double = s.cardPrice ?: officialCardPrice(s) ?: 0.0

    /** Premier jour où la carte n'est plus valable. */
    fun cardEnd(s: Settings): LocalDate? = when (s.duration) {
        Duration.NONE -> null
        Duration.CUSTOM -> s.cardEnd
        else -> s.cardEnd ?: s.cardStart?.plusMonths(s.duration.months!!)
    }

    /** Coordonnées effectives (lat, lon, rayon) d'une salle. */
    fun coords(s: Settings, gym: Gym): Triple<Double, Double, Int> {
        val o = s.overrides[gym.id]
        return Triple(o?.latitude ?: gym.latitude, o?.longitude ?: gym.longitude, o?.radius ?: s.radius)
    }

    /** Séances comptées sur la carte en cours (toutes si pas d'abonnement). */
    fun cardVisits(s: Settings, visits: List<Visit>): List<Visit> {
        if (s.duration == Duration.NONE) return visits
        val start = s.cardStart
        val end = cardEnd(s)
        return visits.filter { v ->
            val d = v.time.toLocalDate()
            (start == null || !d.isBefore(start)) && (end == null || d.isBefore(end))
        }
    }

    /** Faut-il compter une entrée détectée automatiquement ? */
    fun shouldCountAuto(s: Settings, visits: List<Visit>, now: LocalDateTime): Boolean =
        !s.onePerDay || visits.none { it.time.toLocalDate() == now.toLocalDate() }

    fun summary(s: Settings, allVisits: List<Visit>, now: LocalDateTime): Summary {
        val visits = cardVisits(s, allVisits).sortedByDescending { it.time }
        val accumulated = r2(visits.sumOf { it.price })
        val price = cardPrice(s)
        val end = cardEnd(s)
        return Summary(
            currentPrice = currentPrice(s, now),
            happyHour = isHappyHour(s, now),
            cardPrice = price,
            cardStart = s.cardStart,
            cardEnd = end,
            daysLeft = end?.let { ChronoUnit.DAYS.between(now.toLocalDate(), it).coerceAtLeast(0) },
            visits = visits,
            accumulated = accumulated,
            rendement = if (price > 0) r1(accumulated / price * 100) else 0.0,
            remaining = r2(price - accumulated),
            costPerVisit = if (visits.isNotEmpty() && price > 0) r2(price / visits.size) else null,
        )
    }
}
