package com.projectx.pa.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackStackTest {

    @Test
    fun startsOnHomeWithNowhereToGoBackTo() {
        val stack = BackStack()

        assertEquals(Screen.HOME, stack.current)
        assertFalse(stack.canGoBack)
    }

    @Test
    fun openingAScreenShowsIt() {
        val stack = BackStack().open(Screen.SETTINGS)

        assertEquals(Screen.SETTINGS, stack.current)
        assertTrue(stack.canGoBack)
    }

    @Test
    fun backReturnsToTheScreenYouCameFrom() {
        val stack = BackStack().open(Screen.HISTORY).open(Screen.CHAT)

        assertEquals(Screen.HISTORY, stack.back().current)
        assertEquals(Screen.HOME, stack.back().back().current)
    }

    @Test
    fun backOnHomeStaysOnHome() {
        val stack = BackStack().back()

        assertEquals(Screen.HOME, stack.current)
        assertFalse(stack.canGoBack)
    }

    @Test
    fun aDoubleTapOpensTheScreenOnce() {
        val stack = BackStack().open(Screen.SETTINGS).open(Screen.SETTINGS)

        assertEquals(Screen.HOME, stack.back().current)
    }

    @Test
    fun survivesBeingSavedAndRestored() {
        val saved = BackStack().open(Screen.HISTORY).open(Screen.CHAT).save()

        val restored = BackStack.restore(saved)

        assertEquals(Screen.CHAT, restored.current)
        assertEquals(Screen.HISTORY, restored.back().current)
    }

    @Test
    fun restoringUnusableDataStartsOnHome() {
        assertEquals(Screen.HOME, BackStack.restore(emptyList()).current)
        assertEquals(Screen.HOME, BackStack.restore(listOf("NO_SUCH_SCREEN")).current)

        val partly = BackStack.restore(listOf("NO_SUCH_SCREEN", "CHAT"))
        assertEquals(Screen.CHAT, partly.current)
        assertEquals(Screen.HOME, partly.back().current)
    }
}
