package io.github.duhaume.kletterkarte.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Region { WIEN, WEST }

enum class Category { ADULT, STUDENT, YOUTH, CHILD }

/** Durée d'abonnement. [months] null = pas de calcul automatique de la fin. */
enum class Duration(val months: Long?) {
    NONE(null), M1(1), M3(3), M6(6), M12(12), TICKET(12), CUSTOM(null)
}

data class Gym(
    val id: String,
    val name: String,
    val region: Region,
    val latitude: Double,
    val longitude: Double,
)

data class GymOverride(val latitude: Double, val longitude: Double, val radius: Int? = null)

data class Settings(
    val trackedGyms: Set<String> = setOf("262", "263", "264", "265"),
    val region: Region = Region.WIEN,
    val category: Category = Category.ADULT,
    val priceNormal: Double? = null,
    val priceHappy: Double? = null,
    val happyUntil: LocalTime = LocalTime.of(15, 0),
    val duration: Duration = Duration.NONE,
    val cardStart: LocalDate? = null,
    val cardPrice: Double? = null,
    val cardEnd: LocalDate? = null,
    val autoCount: Boolean = false,
    val radius: Int = 150,
    val onePerDay: Boolean = true,
    val notifyTime: LocalTime = LocalTime.of(9, 0),
    val overrides: Map<String, GymOverride> = emptyMap(),
)

data class Visit(
    val time: LocalDateTime,
    val gymId: String?,
    val price: Double,
    val auto: Boolean,
)

data class Summary(
    val currentPrice: Double,
    val happyHour: Boolean,
    val cardPrice: Double,
    val cardStart: LocalDate?,
    val cardEnd: LocalDate?,
    val daysLeft: Long?,
    val visits: List<Visit>,
    val accumulated: Double,
    val rendement: Double,
    val remaining: Double,
    val costPerVisit: Double?,
)
