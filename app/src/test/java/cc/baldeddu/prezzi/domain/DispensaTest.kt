package cc.baldeddu.prezzi.domain

import cc.baldeddu.prezzi.data.TrackerJson
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DispensaTest {
    private val milk = Product(1, "Latte", "Bianco", "L", 2.0)
    private val legacy = milk.copy(id = 2, unit = "pezzo", basketQuantity = 4.0)
    private val day = LocalDate.of(2026, 12, 1)
    private val data = TrackerData(listOf(milk, legacy), listOf(
        Observation(1, 1, 130, day.minusYears(1)),
        Observation(2, 1, 140, day),
        Observation(3, 1, 145, day),
        Observation(4, 2, 1000, day.minusDays(10)),
        Observation(5, 2, 1100, day),
    ))

    @Test fun coverageUsesDistinctProductsAndKeepsTheSameComparison() {
        val window = ComparisonWindow(365, "12 mesi")
        val metric = inflationFor(data, window)
        assertEquals(1, metric.priorProducts)
        assertEquals(2, metric.currentProducts)
        assertEquals(1, metric.matched)
        assertFalse(metric.lowCoverage(2))
        assertTrue(metric.lowCoverage(3))
        val missing = inflationFor(data, ComparisonWindow(90, "3 mesi"))
        assertEquals(0, missing.priorProducts)
        assertFalse(missing.lowCoverage(2))
        assertNull(missing.rate)
    }

    @Test fun latestTotalAndAnnualEffectUseDifferentProductSets() {
        val trends = basketTrends(data)
        val current = trends.matched.last()
        assertEquals(4690.0, current.priceCents, 1e-8)
        assertEquals(30.0, current.differenceCents, 1e-8)
        assertEquals(30.0, trends.annual!!.differenceCents, 1e-8)
        assertEquals(1, trends.annual!!.matchedCount)
        assertEquals(430.0, trends.chained.last().priceChangeCents, 1e-8)
        assertEquals(current.priceCents, data.latestByProduct().sumOf { (p, o) -> p.basketQuantity * o.unitPriceCents }, 1e-8)
    }

    @Test fun shortcutsRespectUnitAndDateAndNeverUseFuturePrices() {
        assertEquals(listOf(2, 1), data.recentProducts().map { it.first.id })
        assertNull(data.lastKnownPrice(2, day.minusDays(11)))
        assertEquals(130, data.lastKnownPrice(1, day.minusDays(1))?.unitPriceCents)
        assertEquals(145, data.lastKnownPrice(1, day)?.unitPriceCents)
        assertNull(data.findProduct("Latte", "Altro", 2))
        val draft = PurchaseDraft("Latte", "Bianco", price = "1,20", date = "2024-01-01", preferredId = 2)
        val body = TrackerJson.purchaseBody(draft, data)
        assertEquals("pezzo", body.getString("unit"))
        assertEquals(4.0, body.getDouble("basketQuantity"), 0.0)
        assertFalse(body.has("preferredId"))
    }
}
