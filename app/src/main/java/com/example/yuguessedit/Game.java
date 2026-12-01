package com.example.yuguessedit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The rules of the game and the built-in songs. Nothing here touches the screen
public final class Game {

    // How many seconds of the song the player hears on attempt 1, 2, 3...
    static final List<Integer> CLIP_SECONDS = Arrays.asList(1, 2, 4, 7, 11, 16);

    // Written in a guess box when the player skips an attempt
    static final String SKIPPED = "⏭";

    // The songs in the game: iTunes song number to the name the player has to guess
    static final Map<Long, String> SONGS = new LinkedHashMap<>();

    static {
        SONGS.put(1725390267L, "Bajaga & Instruktori - Muzika na struju");
        SONGS.put(1725386033L, "Bajaga & Instruktori - Tišina");
        SONGS.put(1768388197L, "Bijelo Dugme - Bitanga i princeza");
        SONGS.put(1534028076L, "Bijelo Dugme - Đurđevdan je, a ja nisam s onom koju volim");
        SONGS.put(1869080128L, "Crvena Jabuka - Bježi kišo s prozora");
        SONGS.put(1768406758L, "Crvena Jabuka - Ima nešto od srca do srca");
        SONGS.put(1578850597L, "Daleka Obala - Kurve");
        SONGS.put(406317923L, "Daleka Obala - Noć je prekrasna");
        SONGS.put(802899375L, "Divlje Jagode - Kap po kap");
        SONGS.put(1768413652L, "Divlje Jagode - Motori");
        SONGS.put(490663483L, "Đavoli - Pričaj mi o ljubavi");
        SONGS.put(1483596690L, "Đorđe Balašević - Ja luzer?");
        SONGS.put(1872071154L, "Indexi - Bacila je sve niz rijeku");
        SONGS.put(1771119618L, "Indexi - Balada");
        SONGS.put(1707538305L, "Jura Stublić & Film - Doći ću ti u snovima");
        SONGS.put(1300161901L, "Jura Stublić & Film - Srce na cesti");
        SONGS.put(562867173L, "Pađen Band - Otkazani let");
        SONGS.put(526373770L, "Pađen Band - Što si mi u kavu stavila");
        SONGS.put(1728658967L, "Leteći Odred - Sanjao sam moju ružicu");
        SONGS.put(926999750L, "Neki to vole vruće - California");
        SONGS.put(979859263L, "Neno Belan & Fiumens - Rijeka snova");
        SONGS.put(1578868185L, "Nosači Zvuka - Funky Ljubavna");
        SONGS.put(406494578L, "Parni Valjak - Jesen u meni");
        SONGS.put(1805023779L, "Parni Valjak - Sve još miriše na nju");
        SONGS.put(406494579L, "Parni Valjak - Zagreb ima isti pozivni");
        SONGS.put(463738226L, "Plavi Orkestar - Lovac i Košuta");
        SONGS.put(380612356L, "Plavi Orkestar - Od rođendana do rođendana");
        SONGS.put(1768401322L, "Prljavo Kazalište - Kiše jesenje");
        SONGS.put(1768401062L, "Prljavo Kazalište - Tu noć kad si se udavala");
        SONGS.put(1570962725L, "Zabranjeno pušenje - Dvanaest sati");
        SONGS.put(1571377092L, "Zabranjeno pušenje - Hadžija ili Bos");
        SONGS.put(1607316423L, "Zabranjeno pušenje - Jugo 45");
        SONGS.put(1565282135L, "Zabranjeno pušenje - Modni Guru");
        SONGS.put(1640114525L, "Zabranjeno pušenje - Lutka sa naslovne strane");
        SONGS.put(1565282134L, "Zabranjeno pušenje - Muzej revolucije");
        SONGS.put(1569292123L, "Zabranjeno pušenje - Pred zatvorenim šankom");
        SONGS.put(1569306747L, "Zabranjeno pušenje - Splitska princeza");
    }

    private Game() {
    }

    // The part of "Artist - Title" before the first " - " (the whole text if there is none)
    static String artistOf(String song) {
        int dash = song.indexOf(" - ");
        return dash < 0 ? song : song.substring(0, dash);
    }

    // The part after the first " - " (the whole text if there is none)
    static String titleOf(String song) {
        int dash = song.indexOf(" - ");
        return dash < 0 ? song : song.substring(dash + 3);
    }

    // Makes text easy to compare: small letters, and č ć ž š đ written as c c z s dj, without ? ' , .
    // ("dž" becomes "dz" because its "ž" becomes "z")
    static String simplify(String text) {
        return text.trim().toLowerCase(Locale.ROOT)
                .replace("č", "c")
                .replace("ć", "c")
                .replace("ž", "z")
                .replace("š", "s")
                .replace("đ", "dj")
                .replaceAll("[?',.]", "");
    }

    // A guess is correct if it matches "Artist - Title" or just "Title"
    static boolean isCorrect(String guess, String song) {
        return simplify(guess).equals(simplify(song)) || simplify(guess).equals(simplify(titleOf(song)));
    }

    // Wrong song, but by the right band: the guess is the band name, "Band - other song" or another of its titles
    static boolean isRightArtist(String guess, String song, Collection<String> songs) {
        String artist = artistOf(song);
        if (simplify(artistOf(guess)).equals(simplify(artist))) return true;
        for (String other : songs) {
            if (artistOf(other).equals(artist) && isCorrect(guess, other)) return true;
        }
        return false;
    }

    // The result that gets shared: one square per attempt, without the song name
    static String shareText(List<String> guesses, boolean won, String song, Collection<String> songs) {
        StringBuilder squares = new StringBuilder();
        for (int i = 0; i < CLIP_SECONDS.size(); i++) {
            if (i >= guesses.size()) squares.append("⬛");
            else if (guesses.get(i).equals(SKIPPED)) squares.append("⬜");
            else if (won && i == guesses.size() - 1) squares.append("🟩");
            else if (isRightArtist(guesses.get(i), song, songs)) squares.append("🟨");
            else squares.append("🟥");
        }
        String result = won ? CLIP_SECONDS.get(guesses.size() - 1) + "s" : "✗";
        return "YuGuessedIt " + squares + " " + result;
    }

    // Songs to suggest for what the player has typed so far
    static List<String> suggestions(String typed, Collection<String> songs) {
        List<String> found = new ArrayList<>();
        if (typed.trim().isEmpty()) return found;
        for (String song : songs) {
            if (simplify(song).contains(simplify(typed))) found.add(song);
        }
        return found;
    }
}
