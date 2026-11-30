package com.example.yuguessedit

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Filter
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.yuguessedit.databinding.ActivityMainBinding
import com.example.yuguessedit.databinding.PopupMenuBinding
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import kotlin.concurrent.thread

// How many seconds of the song the player hears on attempt 1, 2, 3...
val CLIP_SECONDS = listOf(1, 2, 4, 7, 11, 16)

// Written in a guess box when the player skips an attempt
const val SKIPPED = "⏭"

// Makes text easy to compare: small letters, and č ć ž š đ written as c c z s dj, without ? ' , .
// ("dž" becomes "dz" because its "ž" becomes "z")
fun simplify(text: String): String {
    return text.trim().lowercase()
        .replace("č", "c")
        .replace("ć", "c")
        .replace("ž", "z")
        .replace("š", "s")
        .replace("đ", "dj")
        .replace(Regex("[?',.]"), "")
}

// A guess is correct if it matches "Artist - Title" or just "Title"
fun isCorrect(guess: String, song: String): Boolean {
    val title = song.substringAfter(" - ")
    return simplify(guess) == simplify(song) || simplify(guess) == simplify(title)
}

// Wrong song, but by the right band: the guess is the band name, "Band - other song" or another of its titles
fun isRightArtist(guess: String, song: String, songs: Collection<String>): Boolean {
    val artist = song.substringBefore(" - ")
    return simplify(guess.substringBefore(" - ")) == simplify(artist) ||
        songs.any { it.substringBefore(" - ") == artist && isCorrect(guess, it) }
}

// The result that gets shared: one square per attempt, without the song name
fun shareText(guesses: List<String>, won: Boolean, song: String, songs: Collection<String>): String {
    val squares = CLIP_SECONDS.indices.joinToString("") { i ->
        val guess = guesses.getOrNull(i)
        when {
            guess == null -> "⬛"
            guess == SKIPPED -> "⬜"
            won && i == guesses.lastIndex -> "🟩"
            isRightArtist(guess, song, songs) -> "🟨"
            else -> "🟥"
        }
    }
    val result = if (won) "${CLIP_SECONDS[guesses.lastIndex]}s" else "✗"
    return "YuGuessedIt $squares $result"
}

// Songs to suggest for what the player has typed so far
fun suggestions(typed: String, songs: Collection<String>): List<String> {
    if (typed.isBlank()) return emptyList()
    return songs.filter { simplify(it).contains(simplify(typed)) }
}

// The list under the typing box. Android's own list does not know that "c" can mean "č",
// so we replace its filter (the part that decides what to show) with our function above
class SongAdapter(context: Context, private val songs: () -> Collection<String>) :
    ArrayAdapter<String>(context, android.R.layout.simple_dropdown_item_1line, mutableListOf()) {

    override fun getFilter() = object : Filter() {
        override fun performFiltering(typed: CharSequence?): FilterResults {
            val found = suggestions(typed?.toString() ?: "", songs())
            return FilterResults().apply {
                values = found
                count = found.size
            }
        }

        override fun publishResults(typed: CharSequence?, results: FilterResults) {
            clear()
            addAll((results.values as List<*>).map { it.toString() })
        }
    }
}

// The songs in the game: iTunes song number to the name the player has to guess
val SONGS = mapOf(
    1725390267L to "Bajaga & Instruktori - Muzika na struju",
    1725386033L to "Bajaga & Instruktori - Tišina",
    1768388197L to "Bijelo Dugme - Bitanga i princeza",
    1534028076L to "Bijelo Dugme - Đurđevdan je, a ja nisam s onom koju volim",
    1869080128L to "Crvena Jabuka - Bježi kišo s prozora",
    1768406758L to "Crvena Jabuka - Ima nešto od srca do srca",
    1578850597L to "Daleka Obala - Kurve",
    406317923L to "Daleka Obala - Noć je prekrasna",
    802899375L to "Divlje Jagode - Kap po kap",
    1768413652L to "Divlje Jagode - Motori",
    490663483L to "Đavoli - Pričaj mi o ljubavi",
    1483596690L to "Đorđe Balašević - Ja luzer?",
    1872071154L to "Indexi - Bacila je sve niz rijeku",
    1771119618L to "Indexi - Balada",
    1707538305L to "Jura Stublić & Film - Doći ću ti u snovima",
    1300161901L to "Jura Stublić & Film - Srce na cesti",
    562867173L to "Pađen Band - Otkazani let",
    526373770L to "Pađen Band - Što si mi u kavu stavila",
    1728658967L to "Leteći Odred - Sanjao sam moju ružicu",
    926999750L to "Neki to vole vruće - California",
    979859263L to "Neno Belan & Fiumens - Rijeka snova",
    1578868185L to "Nosači Zvuka - Funky Ljubavna",
    406494578L to "Parni Valjak - Jesen u meni",
    1805023779L to "Parni Valjak - Sve još miriše na nju",
    406494579L to "Parni Valjak - Zagreb ima isti pozivni",
    463738226L to "Plavi Orkestar - Lovac i Košuta",
    380612356L to "Plavi Orkestar - Od rođendana do rođendana",
    1768401322L to "Prljavo Kazalište - Kiše jesenje",
    1768401062L to "Prljavo Kazalište - Tu noć kad si se udavala",
    1570962725L to "Zabranjeno pušenje - Dvanaest sati",
    1571377092L to "Zabranjeno pušenje - Hadžija ili Bos",
    1607316423L to "Zabranjeno pušenje - Jugo 45",
    1565282135L to "Zabranjeno pušenje - Modni Guru",
    1640114525L to "Zabranjeno pušenje - Lutka sa naslovne strane",
    1565282134L to "Zabranjeno pušenje - Muzej revolucije",
    1569292123L to "Zabranjeno pušenje - Pred zatvorenim šankom",
    1569306747L to "Zabranjeno pušenje - Splitska princeza"
)

class MainActivity : AppCompatActivity() {

    // binding gives access to every element in activity_main.xml
    private lateinit var binding: ActivityMainBinding

    // Songs
    private var previews = mapOf<String, String>() // song name to its internet address, or its file on the phone
    private var startTimes = mapOf<String, Int>() // own songs only: the second where playing begins

    // false: the built-in songs from the internet. true: the player's own songs, no internet needed
    private val offline get() = preferences().getBoolean("offline", false)

    // Opens the phone's file chooser
    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addSong(uri)
    }
    private var currentSong = ""
    private var player: MediaPlayer? = null
    private val timer = Handler(Looper.getMainLooper()) // stops the song after a few seconds

    // Current round
    private var attempt = 0 // 0 is the first attempt
    private var roundOver = false
    private var won = false
    private var guesses = listOf<String>() // what the player typed in this round
    private var usedSongs = setOf<String>() // songs already played, so they don't repeat

    // Statistics
    private var streak = 0
    private var record = 0
    private var played = 0
    private var wins = 0
    private var winSeconds = 0 // total clip seconds needed in all won rounds

    // Runs once, when the app opens
    override fun onCreate(savedInstanceState: Bundle?) {
        // The saved theme has to be set before the screen is made
        if (preferences().contains("darkTheme")) {
            applyTheme(preferences().getBoolean("darkTheme", true))
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadStats()

        // Suggestions shown while the player types
        binding.etGuess.setAdapter(SongAdapter(this) { songNames() })

        // Keeps the screen clear of the status bar and the keyboard.
        // When the keyboard opens, scrolls so the typing box is visible
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val space = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(space.left, space.top, space.right, space.bottom)

            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                view.post {
                    val box = binding.etGuess
                    box.requestRectangleOnScreen(Rect(0, 0, box.width, box.height))
                }
            }
            insets
        }

        // The "done" key on the keyboard does the same as the guess button
        binding.etGuess.setOnEditorActionListener { _, _, _ ->
            if (!roundOver && binding.btnGuess.isEnabled) checkGuess()
            true
        }

        // What each button does
        binding.btnPlay.setOnClickListener { playSong() }
        binding.btnSkip.setOnClickListener { skipSong() }
        binding.btnGuess.setOnClickListener { if (roundOver) newRound() else checkGuess() }
        binding.btnMenu.setOnClickListener { showMenu() }
        binding.btnShare.setOnClickListener { shareResult() }

        // Volume slider
        binding.sbVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                player?.setVolume(progress / 100f, progress / 100f)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {
                saveGame()
            }
        })

        loadGame()
        loadSongs()
    }

    // Asks iTunes for the preview address of every song. Internet work must not freeze the screen,
    // so it runs on a second "thread" and returns to the screen with runOnUiThread
    private fun loadSongs() {
        binding.tvMode.setText(if (offline) R.string.my_songs else R.string.mode)
        showStats()
        if (offline) {
            val mine = preferences().mySongs()
            startTimes = mine.associate { it.name to it.start }
            songsReady(mine.associate { it.name to File(filesDir, it.file).path })
            return
        }
        startTimes = mapOf()
        previews = mapOf()
        binding.tvFeedback.setText(R.string.loading)
        setButtonsEnabled(false)

        thread {
            val found = mutableMapOf<String, String>()
            try {
                val ids = SONGS.keys.joinToString(",")
                val answer = URL("https://itunes.apple.com/lookup?id=$ids&country=si").readText()
                val results = JSONObject(answer).getJSONArray("results")

                for (i in 0 until results.length()) {
                    val result = results.getJSONObject(i)
                    val name = SONGS[result.optLong("trackId")]
                    val url = result.optString("previewUrl")
                    if (name != null && url.isNotEmpty()) found[name] = url
                }
            } catch (e: Exception) {
                // No internet or a bad answer: "found" stays empty
            }

            runOnUiThread {
                // Stop if this screen was closed, or the player switched to their own songs in the meantime
                if (isDestroyed || offline) return@runOnUiThread
                songsReady(found)
            }
        }
    }

    private fun songsReady(found: Map<String, String>) {
        previews = found
        if (previews.isEmpty()) {
            setButtonsEnabled(false)
            binding.tvFeedback.setText(if (offline) R.string.no_songs else R.string.no_internet)
            binding.btnPlay.isEnabled = !offline // online: pressing play tries again
        } else {
            setButtonsEnabled(true)
            // Continue the saved round, or start a new one if there is none
            if (currentSong in previews) showRound() else newRound()
        }
    }

    // The names of all songs in the current mode
    private fun songNames(): Collection<String> = if (offline) startTimes.keys else SONGS.values

    // Each mode has its own saved round and statistics
    private fun switchMode() {
        stopSong()
        saveGame()
        preferences().edit().putBoolean("offline", !offline).apply()
        previews = mapOf()
        startTimes = mapOf()
        loadStats()
        loadGame()
        showRound()
        loadSongs()
    }

    private fun showMySongs() {
        val songs = preferences().mySongs()
        val rows = songs.map { "${it.name}  (${it.start} s)" }.toTypedArray()
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.my_songs)
            .setPositiveButton(R.string.add_song) { _, _ -> pickFile.launch(arrayOf("audio/mpeg")) }
            .setNegativeButton("✕", null)
        if (songs.isEmpty()) dialog.setMessage(R.string.no_songs)
        else dialog.setItems(rows) { _, i -> editSong(songs[i], null) }
        dialog.show()
    }

    // Reads the artist and title from the chosen mp3, then lets the player correct them
    private fun addSong(uri: Uri) {
        val info = MediaMetadataRetriever()
        try {
            info.setDataSource(this, uri)
            val artist = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
            val title = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
            val file = "song_${System.currentTimeMillis()}.mp3"
            editSong(MySong(file, "$artist - $title", 0), uri)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.bad_file, Toast.LENGTH_LONG).show()
        } finally {
            info.release()
        }
    }

    // The form for a new song (newFile is the chosen mp3) or a saved one (newFile is null)
    private fun editSong(song: MySong, newFile: Uri?) {
        fun field(hintText: Int, value: String) = EditText(this).apply {
            setHint(hintText)
            setText(value)
            setSingleLine()
        }
        val artist = field(R.string.artist, song.name.substringBefore(" - "))
        val title = field(R.string.song_title, song.name.substringAfter(" - "))
        val start = field(R.string.start_second, song.start.toString())
        start.inputType = InputType.TYPE_CLASS_NUMBER
        val startLabel = TextView(this).apply { setText(R.string.start_second) }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val space = (20 * resources.displayMetrics.density).toInt()
            setPadding(space, 0, space, 0)
            listOf(artist, title, startLabel, start).forEach { addView(it) }
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.song_details)
            .setView(form)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton("✕", null)
        if (newFile == null) builder.setNeutralButton(R.string.delete) { _, _ -> deleteSong(song) }
        val dialog = builder.show()

        // Set after show(), so the form stays open when something is filled in wrong
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = songName(artist.text.toString(), title.text.toString())
            val second = start.text.toString().toIntOrNull()
            val others = preferences().mySongs().filter { it.file != song.file }
            val path = File(filesDir, song.file)
            val error = when {
                artist.text.isBlank() || title.text.isBlank() -> R.string.fill_names
                others.any { simplify(it.name) == simplify(name) } -> R.string.duplicate_song
                second == null || second * 1000L >= length(newFile ?: Uri.fromFile(path)) -> R.string.bad_start
                newFile != null && !copySong(newFile, path) -> R.string.bad_file
                else -> null
            }
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            } else {
                stopSong()
                preferences().saveMySongs(others + MySong(song.file, name, second!!))
                dialog.dismiss()
                loadSongs()
            }
        }
    }

    // How long an audio file is, in milliseconds. 0 if it can not be read
    private fun length(uri: Uri): Long {
        val info = MediaMetadataRetriever()
        return try {
            info.setDataSource(this, uri)
            info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0
        } catch (e: Exception) {
            0
        } finally {
            info.release()
        }
    }

    // Keeps a copy inside the app, so the song still works if the original is moved or deleted
    // shortcut: copies on the screen thread; move to a second thread if big files make the app stutter
    private fun copySong(from: Uri, to: File): Boolean = try {
        contentResolver.openInputStream(from)!!.use { input ->
            to.outputStream().use { input.copyTo(it) }
        }
        true
    } catch (e: Exception) {
        to.delete()
        false
    }

    private fun deleteSong(song: MySong) {
        stopSong()
        preferences().saveMySongs(preferences().mySongs() - song)
        File(filesDir, song.file).delete()
        loadSongs()
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnPlay.isEnabled = enabled
        binding.btnSkip.isEnabled = enabled
        binding.btnGuess.isEnabled = enabled
    }

    // Runs when the player leaves the app
    override fun onStop() {
        super.onStop()
        stopSong()
        saveGame()
    }

    // Picks a song that was not played yet and starts a new round
    private fun newRound() {
        stopSong()

        var unused = previews.keys.filter { it !in usedSongs }
        if (unused.isEmpty()) {
            // Every song was played, so start again (but not with the same song twice in a row)
            usedSongs = setOf()
            unused = previews.keys.filter { it != currentSong }.ifEmpty { previews.keys.toList() }
        }
        currentSong = unused.random()
        usedSongs = usedSongs + currentSong

        attempt = 0
        roundOver = false
        won = false
        guesses = listOf()
        binding.etGuess.setText("")
        showRound()
        saveGame()
    }

    // Draws the current round on the screen: guess boxes, bar, message and button
    private fun showRound() {
        guessBoxes().forEachIndexed { i, box ->
            if (i >= guesses.size) {
                box.text = ""
                box.setBackgroundResource(R.drawable.box_empty)
            } else if (guesses[i] == SKIPPED) {
                box.text = SKIPPED
                box.setBackgroundResource(R.drawable.box_secondary)
            } else if (won && i == guesses.lastIndex) {
                box.text = "${guesses[i]}  ✓"
                box.setBackgroundResource(R.drawable.box_primary)
            } else if (isRightArtist(guesses[i], currentSong, songNames())) {
                box.text = "${guesses[i]}  ♪"
                box.setBackgroundResource(R.drawable.box_artist)
            } else {
                box.text = "${guesses[i]}  ✗"
                box.setBackgroundResource(R.drawable.box_secondary)
            }
        }

        binding.tvFeedback.text = when {
            won -> getString(R.string.correct, currentSong)
            roundOver -> getString(R.string.answer, currentSong)
            guesses.isEmpty() -> getString(R.string.start_hint)
            guesses.last() == SKIPPED -> getString(R.string.skipped, CLIP_SECONDS.size - attempt)
            else -> getString(R.string.wrong, CLIP_SECONDS.size - attempt)
        }
        binding.pbClip.progress = attempt + 1
        binding.btnGuess.setText(if (roundOver) R.string.next_song else R.string.guess)
        binding.btnShare.visibility = if (roundOver) View.VISIBLE else View.GONE
        showStats()
    }

    // Opens Android's "share" window, so the player can pick an app to send the result with
    private fun shareResult() {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, shareText(guesses, won, currentSong, songNames()))
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun playSong() {
        if (previews.isEmpty()) {
            loadSongs()
            return
        }
        stopSong()

        val newPlayer = MediaPlayer()
        player = newPlayer
        binding.btnPlay.setText(R.string.playing)

        val volume = binding.sbVolume.progress / 100f
        newPlayer.setVolume(volume, volume)

        // The song first has to load. Then it jumps to its start second, and then it plays
        val begin = (startTimes[currentSong] ?: 0) * 1000
        newPlayer.setOnPreparedListener {
            newPlayer.seekTo(begin.toLong(), MediaPlayer.SEEK_CLOSEST)
        }
        newPlayer.setOnSeekCompleteListener {
            newPlayer.start()
            // While guessing, play only a short clip. After the round, play the whole preview.
            if (!roundOver) {
                // Sound can start a bit late on slow internet, so check how much of the song
                // has really played instead of counting time on a clock
                val end = begin + CLIP_SECONDS[attempt] * 1000
                timer.post(object : Runnable {
                    override fun run() {
                        if (newPlayer.currentPosition >= end) stopSong() else timer.postDelayed(this, 20)
                    }
                })
            }
        }
        newPlayer.setOnCompletionListener { stopSong() } // the preview reached its end
        newPlayer.setOnErrorListener { _, _, _ ->
            stopSong()
            binding.tvFeedback.setText(if (offline) R.string.bad_file else R.string.no_internet)
            true
        }
        try {
            newPlayer.setDataSource(previews.getValue(currentSong))
            newPlayer.prepareAsync()
        } catch (e: IOException) {
            stopSong()
            binding.tvFeedback.setText(R.string.bad_file)
        }
    }

    private fun stopSong() {
        timer.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        binding.btnPlay.setText(R.string.play)
    }

    private fun checkGuess() {
        val guess = binding.etGuess.text.toString()
        if (guess.isBlank()) return

        binding.etGuess.dismissDropDown() // closes the list of suggestions
        stopSong()
        binding.etGuess.setText("")
        guesses = guesses + guess

        if (isCorrect(guess, currentSong)) {
            endRound(true)
            hideKeyboard()
            showWinPopup()
        } else {
            vibrate()
            if (attempt == CLIP_SECONDS.lastIndex) {
                endRound(false) // that was the last attempt
            } else {
                attempt++
            }
        }
        showRound()
        saveGame()
    }

    // The window that pops up after a correct guess
    private fun showWinPopup() {
        AlertDialog.Builder(this)
            .setTitle(R.string.win_title)
            .setMessage(getString(R.string.win_message, currentSong, CLIP_SECONDS[attempt]))
            .setPositiveButton(R.string.next_song) { _, _ -> newRound() }
            .setNeutralButton(R.string.share) { _, _ -> shareResult() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // A short buzz of 200 milliseconds
    private fun vibrate() {
        val vibrator = getSystemService(Vibrator::class.java)
        vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun hideKeyboard() {
        binding.etGuess.clearFocus()
        WindowCompat.getInsetsController(window, binding.etGuess).hide(WindowInsetsCompat.Type.ime())
    }

    // Uses up one attempt to hear a longer clip. After the round, moves to the next song
    private fun skipSong() {
        if (roundOver) {
            newRound()
            return
        }
        stopSong()
        guesses = guesses + SKIPPED
        if (attempt == CLIP_SECONDS.lastIndex) {
            endRound(false) // that was the last attempt
        } else {
            attempt++
        }
        showRound()
        saveGame()
    }

    private fun endRound(isWin: Boolean) {
        roundOver = true
        won = isWin
        played++
        if (won) {
            wins++
            streak++
            winSeconds += CLIP_SECONDS[attempt]
            if (streak > record) record = streak
        } else {
            streak = 0
        }
        saveStats()
        showStats()
    }

    // The six boxes where guesses are written
    private fun guessBoxes() = listOf(
        binding.tvGuess1, binding.tvGuess2, binding.tvGuess3,
        binding.tvGuess4, binding.tvGuess5, binding.tvGuess6
    )

    private fun showStats() {
        val winRate = if (played > 0) wins * 100 / played else 0
        val average = if (wins > 0) winSeconds.toFloat() / wins else 0f

        binding.tvStreak.text = getString(R.string.stat_streak, streak)
        binding.tvRecord.text = getString(R.string.stat_record, record)
        binding.tvWinRate.text = getString(R.string.stat_win_rate, winRate)
        binding.tvAverage.text = getString(R.string.stat_average, average)
    }

    // SharedPreferences keeps small values on the phone, even after the app is closed
    private fun preferences() = getSharedPreferences("game", MODE_PRIVATE)

    // The round and statistics of the current mode ("game" also holds the settings)
    private fun modeData() = if (offline) getSharedPreferences("offline", MODE_PRIVATE) else preferences()

    private fun loadStats() {
        val saved = modeData()
        streak = saved.getInt("streak", 0)
        record = saved.getInt("record", 0)
        played = saved.getInt("played", 0)
        wins = saved.getInt("wins", 0)
        winSeconds = saved.getInt("winSeconds", 0)
    }

    private fun saveStats() {
        modeData().edit()
            .putInt("streak", streak)
            .putInt("record", record)
            .putInt("played", played)
            .putInt("wins", wins)
            .putInt("winSeconds", winSeconds)
            .apply()
    }

    // Saves the current round and the volume
    private fun saveGame() {
        preferences().edit().putInt("volume", binding.sbVolume.progress).apply()
        modeData().edit()
            .putString("song", currentSong)
            .putInt("attempt", attempt)
            .putBoolean("roundOver", roundOver)
            .putBoolean("won", won)
            .putString("guesses", guesses.joinToString("\n")) // one guess per line
            .putStringSet("usedSongs", usedSongs)
            .putString("typed", binding.etGuess.text.toString())
            .apply()
    }

    private fun loadGame() {
        val saved = modeData()
        currentSong = saved.getString("song", "")!!
        attempt = saved.getInt("attempt", 0)
        roundOver = saved.getBoolean("roundOver", false)
        won = saved.getBoolean("won", false)
        guesses = saved.getString("guesses", "")!!.lines().filter { it.isNotEmpty() }
        usedSongs = saved.getStringSet("usedSongs", setOf())!!.toSet()
        binding.etGuess.setText(saved.getString("typed", ""), false) // false: don't open suggestions
        binding.sbVolume.progress = preferences().getInt("volume", 70)
    }

    private fun applyTheme(dark: Boolean) {
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    // The menu that opens from the top right button
    private fun showMenu() {
        val menu = PopupMenuBinding.inflate(layoutInflater)
        val width = (260 * resources.displayMetrics.density).toInt()
        val popup = PopupWindow(menu.root, width, -2, true) // -2 means "as tall as the content"
        menu.tvUsername.text = preferences().getString("name", getString(R.string.default_name))

        menu.btnProfile.setOnClickListener {
            popup.dismiss()
            changeName()
        }
        menu.btnMode.setText(if (offline) R.string.online_mode else R.string.my_songs_mode)
        menu.btnMode.setOnClickListener {
            popup.dismiss()
            switchMode()
        }
        menu.btnSongs.setOnClickListener {
            popup.dismiss()
            if (offline) {
                showMySongs()
                return@setOnClickListener
            }
            val list = SONGS.values.joinToString("\n")
            AlertDialog.Builder(this).setTitle(R.string.songs).setMessage(list)
                .setPositiveButton("✕", null).show()
        }
        menu.btnTheme.setOnClickListener {
            popup.dismiss()
            // Switch between the dark and light colors, and remember the choice
            val nightFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val isDark = nightFlags == Configuration.UI_MODE_NIGHT_YES
            preferences().edit().putBoolean("darkTheme", !isDark).apply()
            applyTheme(!isDark)
        }
        menu.btnLanguage.setOnClickListener {
            popup.dismiss()
            chooseLanguage()
        }
        popup.showAsDropDown(binding.btnMenu)
    }

    // Changes the language of the whole app. Texts come from values (English) or values-hr (Croatian)
    private fun chooseLanguage() {
        val names = arrayOf("Hrvatski", "English")
        val codes = arrayOf("hr", "en")

        AlertDialog.Builder(this)
            .setTitle(R.string.language)
            .setItems(names) { _, choice ->
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(codes[choice]))
            }
            .show()
    }

    private fun changeName() {
        val input = EditText(this)
        input.setText(preferences().getString("name", getString(R.string.default_name)))

        AlertDialog.Builder(this)
            .setTitle(R.string.profile)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                preferences().edit().putString("name", input.text.toString()).apply()
            }
            .show()
    }
}
