package app.untitledlauncher.search

import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.commandWords
import app.untitledlauncher.ui.settings.turned
import app.untitledlauncher.ui.settings.with
import app.untitledlauncher.ui.settings.without
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The commands' words: turned off, added, and what's left of the typed text after them. */
class CommandWordsTest {
    private val s = LauncherSettings()

    @Test
    fun noWordSaysTwoThings() {
        val all = CommandAction.entries.flatMap { a -> a.words.map { CommandWords.fold(it) to a } }
        for ((word, uses) in all.groupBy({ it.first }, { it.second })) assertEquals(word, 1, uses.size)
    }

    @Test
    fun aWordTurnedOffIsNoLongerRead() {
        val w = s.turned(CommandAction.Bluetooth, "bt", false).commandWords()
        assertTrue(Commands.find("bt", words = w).isEmpty())
        assertEquals("bluetooth", Commands.find("bluetooth", words = w).single().value)
        // All off: the action is off, begun words too.
        val none = CommandAction.Torch.words.fold(s) { x, word -> x.turned(CommandAction.Torch, word, false) }.commandWords()
        assertTrue(CommandAction.Torch.words.all { Commands.find(it, words = none).isEmpty() })
        assertTrue(Commands.startedBy("flash", none).isEmpty())
    }

    @Test
    fun ownWordsWorkAndCanGo() {
        val mine = s.with(CommandAction.Call, "Bigophone").with(CommandAction.Task, "faut que je")
        val w = mine.commandWords()
        assertEquals("Léa Dupont-Ray", Commands.find("bigophone Léa Dupont-Ray", words = w).single().value)
        assertEquals("Appeler Paul", Answers.capture("Faut que je Appeler Paul", words = w)?.value)
        assertEquals(CommandAction.Call, w.takenBy("bigophone"))
        assertEquals(emptyMap<String, List<String>>(), mine.without(CommandAction.Call, "Bigophone").without(CommandAction.Task, "faut que je").commandsAdded)
        // One of its own, turned off: added again, it's only turned on.
        val back = s.turned(CommandAction.Volume, "vol", false).with(CommandAction.Volume, "Vol")
        assertEquals(s, back)
    }

    @Test
    fun theWordsAreEnglishWhateverThePhone() {
        for (q in listOf("lampe", "minuteur 10 min", "appeler Léa", "tâche payer", "courses lait")) {
            assertTrue(q, Commands.find(q).isEmpty() && Answers.capture(q) == null)
        }
        for ((q, v) in listOf("bt" to "bluetooth", "vol" to "volume", "directions Rome" to "Rome", "go to Rome" to "Rome")) assertEquals(v, Commands.find(q).single().value)
    }

    @Test
    fun aTimeWithoutAWordCanBeTurnedOff() {
        val w = s.turned(CommandAction.Timer, "", false).turned(CommandAction.Alarm, "", false).commandWords()
        assertTrue(Answers.find("10 min", w).isEmpty())
        assertTrue(Answers.find("7pm", w).isEmpty())
        assertEquals("600", Answers.find("timer 10 min", w).single().value)
        assertEquals("7:30", Answers.find("alarm 7h30", w).single().value)
    }

    @Test
    fun theTailKeepsItsSpelling() {
        assertEquals("Évry", Commands.find("Go to Évry").single().value)
        assertEquals("Jean-Paul", Commands.find("call Jean-Paul").single().value)
        assertEquals("maman", Commands.find("text maman").single().value)
        // A word of one's own, then the little one the language puts after it.
        val own = s.with(CommandAction.Directions, "itinéraire").with(CommandAction.Call, "téléphoner").commandWords()
        assertEquals("Évry", Commands.find("Itinéraire vers Évry", words = own).single().value)
        assertEquals("Jean-Paul", Commands.find("téléphoner à Jean-Paul", words = own).single().value)
        assertEquals("bluetooth", Commands.find("Bluetooth").single().value)
        assertEquals("wifi", Commands.find("Wi-Fi").single().value)
        assertNull(CommandWords.Default.after(CommandAction.Call, "caller Paul"))
    }

    @Test
    fun commandsOffLeavesTheAnswers() {
        assertTrue(Answers.find("10 min", commands = false).isEmpty())
        assertEquals(AnswerKind.Timer, Answers.find("10 min", answers = false).single().kind)
        assertEquals(AnswerKind.Calc, Answers.find("2+2", commands = false).single().kind)
        assertTrue(Answers.find("2+2", answers = false).isEmpty())
    }
}
