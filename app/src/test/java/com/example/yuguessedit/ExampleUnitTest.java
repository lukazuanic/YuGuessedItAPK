package com.example.yuguessedit;

import static com.example.yuguessedit.Game.SKIPPED;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ExampleUnitTest {
    @Test
    public void guessChecking() {
        String song = "Bijelo Dugme - Đurđevdan";
        assertTrue(Game.isCorrect(" đurđevdan ", song));
        assertTrue(Game.isCorrect("bijelo dugme - ĐURĐEVDAN", song));
        assertFalse(Game.isCorrect("Bijelo Dugme", song));
        assertTrue(Game.isCorrect("djurdjevdan", song));
        assertTrue(Game.isCorrect("dzemper cacak sema", "Dž - Džemper Čačak šema"));
    }

    @Test
    public void ownSongNames() {
        String name = MySong.songName(" AC - DC ", " Thunder - Live ");
        assertEquals("AC-DC - Thunder - Live", name);
        assertTrue(Game.isCorrect("Thunder - Live", name));
    }

    @Test
    public void songSuggestions() {
        List<String> songs = Arrays.asList("Plavi Orkestar - Lovac i Košuta", "Đavoli - Pričaj mi o ljubavi");
        assertEquals(Collections.singletonList(songs.get(0)), Game.suggestions("kosu", songs));
        assertEquals(Collections.singletonList(songs.get(1)), Game.suggestions("djavoli", songs));
        assertEquals(Collections.singletonList(songs.get(0)), Game.suggestions("lovac i kosuta", songs));
        assertTrue(Game.suggestions("", songs).isEmpty());
    }

    @Test
    public void artistHintAndSharing() {
        String song = "Indexi - Balada";
        List<String> songs = Arrays.asList(song, "Indexi - Bacila je sve niz rijeku", "Divlje Jagode - Motori");
        assertTrue(Game.isRightArtist("indexi", song, songs));
        assertTrue(Game.isRightArtist("bacila je sve niz rijeku", song, songs));
        assertFalse(Game.isRightArtist("Motori", song, songs));
        assertEquals(
                "YuGuessedIt ⬜🟥🟨🟩⬛⬛ 7s",
                Game.shareText(Arrays.asList(SKIPPED, "Motori", "Indexi", "Balada"), true, song, songs));
        assertEquals("YuGuessedIt ⬜⬜⬜⬜⬜⬜ ✗",
                Game.shareText(Collections.nCopies(6, SKIPPED), false, song, songs));
    }
}
