package com.example.yuguessedit

import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun guessChecking() {
        val song = "Bijelo Dugme - Đurđevdan"
        assertTrue(isCorrect(" đurđevdan ", song))
        assertTrue(isCorrect("bijelo dugme - ĐURĐEVDAN", song))
        assertFalse(isCorrect("Bijelo Dugme", song))
        assertTrue(isCorrect("djurdjevdan", song))
        assertTrue(isCorrect("dzemper cacak sema", "Dž - Džemper Čačak šema"))
    }

    @Test
    fun ownSongNames() {
        val name = songName(" AC - DC ", " Thunder - Live ")
        assertEquals("AC-DC - Thunder - Live", name)
        assertTrue(isCorrect("Thunder - Live", name))
    }

    @Test
    fun songSuggestions() {
        val songs = listOf("Plavi Orkestar - Lovac i Košuta", "Đavoli - Pričaj mi o ljubavi")
        assertEquals(listOf(songs[0]), suggestions("kosu", songs))
        assertEquals(listOf(songs[1]), suggestions("djavoli", songs))
        assertEquals(listOf(songs[0]), suggestions("lovac i kosuta", songs))
        assertTrue(suggestions("", songs).isEmpty())
    }

    @Test
    fun artistHintAndSharing() {
        val song = "Indexi - Balada"
        val songs = listOf(song, "Indexi - Bacila je sve niz rijeku", "Divlje Jagode - Motori")
        assertTrue(isRightArtist("indexi", song, songs))
        assertTrue(isRightArtist("bacila je sve niz rijeku", song, songs))
        assertFalse(isRightArtist("Motori", song, songs))
        assertEquals(
            "YuGuessedIt ⬜🟥🟨🟩⬛⬛ 7s",
            shareText(listOf(SKIPPED, "Motori", "Indexi", "Balada"), true, song, songs)
        )
        assertEquals("YuGuessedIt ⬜⬜⬜⬜⬜⬜ ✗", shareText(List(6) { SKIPPED }, false, song, songs))
    }
}
