package io.github.duhaume.kletterkarte.core

/** Salles : id de l'API boulderbar.net -> coordonnées approximatives (modifiables dans l'app). */
object Gyms {
    val all: List<Gym> = listOf(
        Gym("262", "Hannovergasse", Region.WIEN, 48.23139, 16.36778),
        Gym("263", "Hauptbahnhof", Region.WIEN, 48.18380, 16.38010),
        Gym("264", "Seestadt", Region.WIEN, 48.22650, 16.50850),
        Gym("265", "Wienerberg", Region.WIEN, 48.17050, 16.33850),
        Gym("284", "St. Pölten", Region.WIEN, 48.21600, 15.62900),
        Gym("260", "Linz", Region.WEST, 48.27000, 14.25600),
        Gym("261", "Salzburg", Region.WEST, 47.81500, 13.05700),
    )
    private val byId = all.associateBy { it.id }
    operator fun get(id: String?): Gym? = id?.let { byId[it] }
}

/** Grille officielle boulderbar.net/preise, valable depuis le 1.8.2026. */
object Prices {
    const val AS_OF = "08/2026"

    /** (normal, happy hour) */
    val single: Map<Region, Map<Category, Pair<Double, Double>>> = mapOf(
        Region.WIEN to mapOf(
            Category.ADULT to (14.5 to 12.3),
            Category.STUDENT to (13.1 to 11.1),
            Category.YOUTH to (11.6 to 9.3),
            Category.CHILD to (10.3 to 8.2),
        ),
        Region.WEST to mapOf(
            Category.ADULT to (13.9 to 11.7),
            Category.STUDENT to (12.5 to 10.1),
            Category.YOUTH to (11.2 to 8.9),
            Category.CHILD to (9.9 to 7.4),
        ),
    )

    val abo: Map<Region, Map<Category, Map<Duration, Double>>> = mapOf(
        Region.WIEN to mapOf(
            Category.ADULT to aboRow(110.0, 260.0, 440.0, 645.0, 700.0),
            Category.STUDENT to aboRow(100.0, 235.0, 400.0, 590.0, 635.0),
            Category.YOUTH to aboRow(70.0, 165.0, 280.0, 410.0, 445.0),
            Category.CHILD to aboRow(null, 115.0, 195.0, 290.0, 315.0),
        ),
        Region.WEST to mapOf(
            Category.ADULT to aboRow(113.0, 265.0, 430.0, 620.0, 675.0),
            Category.STUDENT to aboRow(102.0, 235.0, 385.0, 565.0, 610.0),
            Category.YOUTH to aboRow(91.0, 170.0, 265.0, 395.0, 430.0),
            Category.CHILD to aboRow(null, 125.0, 190.0, 280.0, 305.0),
        ),
    )

    private fun aboRow(m1: Double?, m3: Double, m6: Double, m12: Double, ticket: Double) =
        buildMap {
            if (m1 != null) put(Duration.M1, m1)
            put(Duration.M3, m3)
            put(Duration.M6, m6)
            put(Duration.M12, m12)
            put(Duration.TICKET, ticket)
        }
}
