package com.example.yuguessedit;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// A song the player added: the copy of the mp3 inside the app, "Artist - Title",
// and the second where playing begins
public class MySong {
    final String file;
    final String name;
    final int start;

    MySong(String file, String name, int start) {
        this.file = file;
        this.name = name;
        this.start = start;
    }

    // The game splits a name at the first " - ", so the artist must not contain it
    static String songName(String artist, String title) {
        return artist.trim().replace(" - ", "-") + " - " + title.trim();
    }

    // The list is kept on the phone as text in JSON format
    static List<MySong> load(SharedPreferences preferences) {
        try {
            JSONArray list = new JSONArray(preferences.getString("mySongs", "[]"));
            List<MySong> songs = new ArrayList<>();
            for (int i = 0; i < list.length(); i++) {
                JSONObject song = list.getJSONObject(i);
                songs.add(new MySong(song.getString("file"), song.getString("name"), song.getInt("start")));
            }
            return songs;
        } catch (JSONException e) {
            // Stop here: carrying on with an empty list would overwrite the saved songs
            throw new IllegalStateException(e);
        }
    }

    static void save(SharedPreferences preferences, List<MySong> songs) {
        JSONArray list = new JSONArray();
        try {
            for (MySong song : songs) {
                list.put(new JSONObject().put("file", song.file).put("name", song.name).put("start", song.start));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        preferences.edit().putString("mySongs", list.toString()).apply();
    }
}
