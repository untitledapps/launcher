package app.untitledlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroceriesTest {
    private val all = setOf(AnswerKind.Note, AnswerKind.Task, AnswerKind.Grocery)
    private val carrefour = GroceryStore(1, "Carrefour")
    private val colruyt = GroceryStore(2, "Colruyt")
    private val epicerie = GroceryStore(3, "Épicerie du coin")
    private val stores = listOf(carrefour, colruyt, epicerie)

    @Test fun theWordThenWhatToBuy() {
        for (q in listOf("groceries milk", "Groceries   milk", "@groceries milk")) {
            val a = Answers.groceries(q, stores, all).single()
            assertEquals(q, "milk", a.value)
            assertEquals(q, null, a.store)
        }
        assertTrue(Answers.groceries("grocer milk", stores, all).isEmpty())
        assertTrue(Answers.groceries("groceries", stores, all).isEmpty())
    }

    @Test fun storeAfterAtCompletesAsTyped() {
        // "@" alone: every store (up to 3) to pick from.
        assertEquals(listOf(carrefour, colruyt, epicerie), Answers.groceries("groceries lait @", stores, all).map { it.store })
        assertEquals(listOf(carrefour, colruyt), Answers.groceries("groceries lait @c", stores, all).map { it.store })
        assertEquals(listOf(colruyt), Answers.groceries("groceries lait @col", stores, all).map { it.store })
        // Accents and case don't matter, and a word inside the name works too.
        assertEquals(listOf(epicerie), Answers.groceries("groceries lait @EPI", stores, all).map { it.store })
        assertEquals(listOf(epicerie), Answers.groceries("groceries lait @coin", stores, all).map { it.store })
        assertEquals("lait", Answers.groceries("groceries lait @col", stores, all).single().value)
    }

    @Test fun unknownStoreFallsBackToTheFirst() {
        val a = Answers.groceries("groceries lait @zzz", stores, all).single()
        assertEquals("lait", a.value)
        assertEquals(null, a.store)
    }

    @Test fun groceriesOffInNotesOffersNothing() {
        assertTrue(Answers.groceries("groceries lait", stores, setOf(AnswerKind.Note, AnswerKind.Task)).isEmpty())
        // No store in Notes yet: it would refuse the item, so it isn't offered.
        assertTrue(Answers.groceries("groceries lait", emptyList(), all).isEmpty())
    }

    @Test fun eachStoreRowHasItsOwnId() {
        val ids = Answers.groceries("groceries lait @", stores, all).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun anyWayOfSayingItWorks() {
        val stores = listOf(GroceryStore(1, "Carrefour"))
        for (typed in listOf("@groceries lait", "groceries lait", "Groceries lait")) {
            val a = Answers.groceries(typed, stores, setOf(AnswerKind.Grocery))
            assertEquals(typed, "lait", a.firstOrNull()?.value)
        }
        assertEquals(AnswerKind.Task, Answers.capture("@task call Paul")?.kind)
    }
}
