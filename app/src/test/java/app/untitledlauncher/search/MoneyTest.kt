package app.untitledlauncher.search

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    private val rates = Money.Rates(0, "2026-12-11", mapOf("USD" to 1.25, "GBP" to 0.85, "JPY" to 175.0))

    @After fun reset() = Money.use(null)

    @Test
    fun converts() {
        Money.use(rates)
        assertEquals(80.0, Money.convert("100 usd to eur")!!.result, 1e-9)
        assertEquals(125.0, Money.convert("100 € en usd")!!.result, 1e-9)
        assertEquals(125.0, Money.convert("€100 to dollars")!!.result, 1e-9)
        assertEquals("GBP", Money.convert("10 eur in £")!!.to)
        assertEquals(68.0, Money.convert("100$ to gbp")!!.result, 1e-9)
    }

    @Test
    fun staysQuiet() {
        assertNull(Money.convert("100 usd to eur")) // off: no rates
        Money.use(rates)
        assertNull(Money.convert("100 km to mi"))
        assertNull(Money.convert("100 abc"))
        assertNull(Money.convert("hello"))
        assertEquals("80 EUR", Money.format(80.0, "EUR"))
    }
}
