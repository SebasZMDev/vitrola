package com.sebas.musicplayer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DragReorderTest {
    @Test
    fun `moved baja y sube un elemento`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
    }

    @Test
    fun `moved ignora indices invalidos o iguales`() {
        val l = listOf(1, 2, 3)
        assertEquals(l, l.moved(1, 1))
        assertEquals(l, l.moved(-1, 2))
        assertEquals(l, l.moved(0, 5))
    }
}
