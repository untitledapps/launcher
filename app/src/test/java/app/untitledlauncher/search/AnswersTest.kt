package app.untitledlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswersTest {
    private fun kinds(q: String) = Answers.find(q).map { it.kind }

    @Test
    fun calculations() {
        assertEquals("54", Calc.format(Calc.eval("12*4.5")!!))
        assertEquals("1024", Calc.format(Calc.eval("2^10")!!))
        assertEquals("12", Calc.format(Calc.eval("15% * 80")!!))
        assertEquals("3.5", Calc.format(Calc.eval("(3+4)/2")!!))
        assertEquals("10", Calc.format(Calc.eval("2,5 x 4")!!))
        assertEquals("120", Calc.format(Calc.eval("5!")!!))
        assertEquals("1", Calc.format(Calc.eval("sin(90)")!!))
        assertEquals("0.333333333333", Calc.format(Calc.eval("1/3")!!))
    }

    @Test
    fun notCalculations() {
        assertNull(Calc.eval("42"))
        assertNull(Calc.eval("-5"))
        assertNull(Calc.eval("youtube"))
        assertNull(Calc.eval("06-12-34-56-78"))
        assertNull(Calc.eval("2+"))
        assertNull(Calc.eval("1/0"))
    }

    @Test
    fun conversions() {
        assertEquals("3.10686 mi", Units.convert("5 km to mi")!!.let { Units.format(it.result, it.to) })
        assertEquals("21.1111 °C", Units.convert("70 f in c")!!.let { Units.format(it.result, it.to) })
        assertEquals("81.6466 kg", Units.convert("180 lb")!!.let { Units.format(it.result, it.to) })
        assertEquals("1 GB", Units.convert("1000 mb to gb")!!.let { Units.format(it.result, it.to) })
        assertNull(Units.convert("5 km to kg"))
        assertNull(Units.convert("5 m"))
        assertNull(Units.convert("spotify"))
    }

    @Test
    fun intents() {
        assertEquals(listOf(AnswerKind.Calc), kinds("2+2"))
        assertEquals(listOf(AnswerKind.Unit), kinds("3 cups"))
        assertEquals(listOf(AnswerKind.Url), kinds("github.com/untitledapps"))
        assertEquals(listOf(AnswerKind.Email), kinds("me@example.org"))
        assertEquals(listOf(AnswerKind.Call, AnswerKind.Message), kinds("+33 6 12 34 56 78"))
        assertEquals(listOf(AnswerKind.Alarm), kinds("7:30"))
        assertEquals("19:00", Answers.find("7pm").single().value)
        assertEquals("6:45", Answers.find("6h45").single().value)
        assertEquals("300", Answers.find("5 min").single().value)
        assertEquals(listOf(AnswerKind.Timer), kinds("timer 2 h"))
        assertTrue(kinds("youtube").isEmpty())
        assertTrue(kinds("7").isEmpty())
        assertTrue(kinds("maps.").isEmpty())
    }
}
