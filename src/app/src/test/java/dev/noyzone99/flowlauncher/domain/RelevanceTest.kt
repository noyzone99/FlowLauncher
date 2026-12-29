package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.search.Relevance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelevanceTest {
    @Test
    fun theCloserToTheStartOfAWordTheBetter() {
        assertEquals(Relevance.Exact, Relevance.of("maps", "maps"))
        assertEquals(Relevance.Start, Relevance.of("maps go", "maps"))
        assertEquals(Relevance.WordStart, Relevance.of("google maps", "maps"))
        assertEquals(Relevance.Inside, Relevance.of("bitmaps", "maps"))
        assertNull(Relevance.of("camera", "maps"))
    }

    @Test
    fun aLaterWordCountsEvenAfterAMatchInsideAnother() {
        assertEquals(Relevance.WordStart, Relevance.of("bitmap map", "map"))
        assertEquals(Relevance.WordStart, Relevance.of("e-mail", "mail"))
    }

    @Test
    fun relevanceSortsFromTheBest() {
        val names = listOf("bitmaps", "google maps", "maps", "maps go")
        assertEquals(listOf("maps", "maps go", "google maps", "bitmaps"), names.sortedBy { Relevance.of(it, "maps") })
    }
}
