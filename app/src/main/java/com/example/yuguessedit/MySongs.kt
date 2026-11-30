package com.example.yuguessedit

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

// A song the player added: the copy of the mp3 inside the app, "Artist - Title",
// and the second where playing begins
data class MySong(val file: String, val name: String, val start: Int)

// The game splits a name at the first " - ", so the artist must not contain it
fun songName(artist: String, title: String) =
    "${artist.trim().replace(" - ", "-")} - ${title.trim()}"

// The list is kept on the phone as text in JSON format
fun SharedPreferences.mySongs(): List<MySong> {
    val list = JSONArray(getString("mySongs", "[]"))
    return (0 until list.length()).map {
        val song = list.getJSONObject(it)
        MySong(song.getString("file"), song.getString("name"), song.getInt("start"))
    }
}

fun SharedPreferences.saveMySongs(songs: List<MySong>) {
    val list = JSONArray()
    songs.forEach {
        list.put(JSONObject().put("file", it.file).put("name", it.name).put("start", it.start))
    }
    edit().putString("mySongs", list.toString()).apply()
}
