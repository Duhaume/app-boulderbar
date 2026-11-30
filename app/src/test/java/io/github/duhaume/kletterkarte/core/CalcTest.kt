package io.github.duhaume.kletterkarte.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CalcTest {
    private val s = Settings()

    @Test fun easter() {
        assertEquals(LocalDate.of(2026, 4, 5), Holidays.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), Holidays.easterSunday(2027))
    }

    @Test fun happyHour() {
        val mondayMorning = LocalDateTime.of(2026, 11, 30, 10, 0)
        assertTrue(Calc.isHappyHour(s, mondayMorning))
        assertEquals(12.3, Calc.currentPrice(s, mondayMorning), 0.001)
        assertEquals(14.5, Calc.currentPrice(s, LocalDateTime.of(2026, 11, 30, 15, 0)), 0.001)
        assertFalse(Calc.isHappyHour(s, LocalDateTime.of(2026, 11, 28, 10, 0))) // samedi
        assertFalse(Calc.isHappyHour(s, LocalDateTime.of(2026, 12, 8, 10, 0)))  // Mariä Empfängnis (mardi)
        assertFalse(Calc.isHappyHour(s, LocalDateTime.of(2026, 4, 6, 10, 0)))   // Ostermontag
    }

    @Test fun overrides() {
        val custom = s.copy(priceHappy = 12.0, region = Region.WEST)
        assertEquals(12.0, Calc.priceHappy(custom), 0.001)
        assertEquals(13.9, Calc.priceNormal(custom), 0.001)
    }

    @Test fun subscription() {
        val card = s.copy(duration = Duration.M3, cardStart = LocalDate.of(2026, 11, 30))
        assertEquals(260.0, Calc.cardPrice(card), 0.001)
        assertEquals(LocalDate.of(2027, 2, 28), Calc.cardEnd(card))
        assertEquals(LocalDate.of(2027, 11, 30), Calc.cardEnd(card.copy(duration = Duration.TICKET)))
        assertEquals(700.0, Calc.cardPrice(card.copy(duration = Duration.TICKET)), 0.001)
        assertEquals(600.0, Calc.cardPrice(card.copy(cardPrice = 600.0)), 0.001)
    }

    @Test fun summary() {
        val card = s.copy(duration = Duration.M3, cardStart = LocalDate.of(2026, 11, 30))
        val visits = listOf(
            Visit(LocalDateTime.of(2026, 11, 20, 18, 0), "262", 14.5, false), // avant la carte
            Visit(LocalDateTime.of(2026, 11, 30, 10, 0), "262", 12.3, true),
            Visit(LocalDateTime.of(2026, 12, 1, 19, 0), "265", 14.5, false),
        )
        val sum = Calc.summary(card, visits, LocalDateTime.of(2026, 12, 2, 12, 0))
        assertEquals(2, sum.visits.size)
        assertEquals(26.8, sum.accumulated, 0.001)
        assertEquals(10.3, sum.rendement, 0.001)
        assertEquals(233.2, sum.remaining, 0.001)
        assertEquals(130.0, sum.costPerVisit!!, 0.001)
        assertEquals(88L, sum.daysLeft)
        assertFalse(Calc.shouldCountAuto(card, visits, LocalDateTime.of(2026, 12, 1, 20, 0)))
        assertTrue(Calc.shouldCountAuto(card, visits, LocalDateTime.of(2026, 12, 2, 20, 0)))
    }
}
