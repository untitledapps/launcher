package app.untitledlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureTest {
    @Test fun noteAndTask() {
        assertEquals(Result.Answer(AnswerKind.Note, "acheter du pain"), Answers.capture("note acheter du pain"))
        assertEquals(Result.Answer(AnswerKind.Task, "call Paul tomorrow 6pm"), Answers.capture("Task call Paul tomorrow 6pm"))
        assertEquals(AnswerKind.Task, Answers.capture("@task appeler maman")?.kind)
    }

    @Test fun notACommand() {
        assertNull(Answers.capture("notes"))
        assertNull(Answers.capture("note"))
        assertNull(Answers.capture("notepad"))
    }

    @Test fun aSectionOffInNotesIsNotOffered() {
        // Tasks turned off in Notes: "task …" isn't offered (Notes would refuse it), notes still are.
        val notesOnly = setOf(AnswerKind.Note)
        assertNull(Answers.capture("task call Paul", notesOnly))
        assertEquals(AnswerKind.Note, Answers.capture("note buy bread", notesOnly)?.kind)
        assertNull(Answers.capture("note buy bread", emptySet()))
    }
}
