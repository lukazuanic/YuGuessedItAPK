package com.example.yuguessedit;

import static com.example.yuguessedit.Game.CLIP_SECONDS;
import static com.example.yuguessedit.Game.SKIPPED;
import static com.example.yuguessedit.Game.SONGS;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.yuguessedit.databinding.ActivityMainBinding;
import com.example.yuguessedit.databinding.PopupMenuBinding;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    // binding gives access to every element in activity_main.xml
    private ActivityMainBinding binding;

    // Songs
    private Map<String, String> previews = new LinkedHashMap<>(); // song name to its internet address, or its file on the phone
    private Map<String, Integer> startTimes = new LinkedHashMap<>(); // own songs only: the second where playing begins

    // Opens the phone's file chooser
    private final ActivityResultLauncher<String[]> pickFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) addSong(uri);
            });
    private String currentSong = "";
    private MediaPlayer player;
    private final Handler timer = new Handler(Looper.getMainLooper()); // stops the song after a few seconds

    // Current round
    private int attempt = 0; // 0 is the first attempt
    private boolean roundOver = false;
    private boolean won = false;
    private final List<String> guesses = new ArrayList<>(); // what the player typed in this round
    private final Set<String> usedSongs = new HashSet<>(); // songs already played, so they don't repeat

    // Statistics
    private int streak = 0;
    private int record = 0;
    private int played = 0;
    private int wins = 0;
    private int winSeconds = 0; // total clip seconds needed in all won rounds

    // Runs once, when the app opens
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The saved theme has to be set before the screen is made
        if (preferences().contains("darkTheme")) {
            applyTheme(preferences().getBoolean("darkTheme", true));
        }
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        forgetRestoredRounds();
        loadStats();

        // Suggestions shown while the player types
        binding.etGuess.setAdapter(new SongAdapter(this, this::songNames));

        // Keeps the screen clear of the status bar and the keyboard.
        // When the keyboard opens, scrolls so the typing box is visible
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets space = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(space.left, space.top, space.right, space.bottom);

            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                view.post(() -> {
                    // requestRectangleOnScreen ignores the padding that keeps the keyboard clear,
                    // so work out how far to scroll for the box to end just above the keyboard
                    Rect box = new Rect();
                    binding.etGuess.getDrawingRect(box);
                    binding.getRoot().offsetDescendantRectToMyCoords(binding.etGuess, box);
                    binding.getRoot().smoothScrollTo(0,
                            box.bottom - view.getHeight() + view.getPaddingBottom());
                });
            }
            return insets;
        });

        // The "done" key on the keyboard does the same as the guess button
        binding.etGuess.setOnEditorActionListener((view, action, event) -> {
            if (!roundOver && binding.btnGuess.isEnabled()) checkGuess();
            return true;
        });

        // What each button does
        binding.btnPlay.setOnClickListener(v -> playSong());
        binding.btnSkip.setOnClickListener(v -> skipSong());
        binding.btnGuess.setOnClickListener(v -> {
            if (roundOver) newRound();
            else checkGuess();
        });
        binding.btnMenu.setOnClickListener(v -> showMenu());
        binding.btnShare.setOnClickListener(v -> shareResult());

        // Volume slider
        binding.sbVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (player != null) player.setVolume(progress / 100f, progress / 100f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                saveGame();
            }
        });

        loadGame();
        loadSongs();
    }

    // After a new install Android can bring back old saved data, with the same songs waiting to be
    // played. Statistics and own songs stay, but the saved rounds are forgotten.
    // The marker file is in the one folder that Android never backs up
    private void forgetRestoredRounds() {
        File marker = new File(getNoBackupFilesDir(), "installed");
        if (marker.exists()) return;
        for (String file : new String[]{"game", "offline"}) {
            SharedPreferences.Editor editor = getSharedPreferences(file, MODE_PRIVATE).edit();
            for (String key : new String[]{"song", "attempt", "roundOver", "won", "guesses", "usedSongs", "typed"}) {
                editor.remove(key);
            }
            editor.apply();
        }
        try {
            marker.createNewFile();
        } catch (IOException e) {
            // Without the marker the rounds are forgotten again next time
        }
    }

    // false: the built-in songs from the internet. true: the player's own songs, no internet needed
    private boolean offline() {
        return preferences().getBoolean("offline", false);
    }

    // Asks iTunes for the preview address of every song. Internet work must not freeze the screen,
    // so it runs on a second "thread" and returns to the screen with runOnUiThread
    private void loadSongs() {
        binding.tvMode.setText(offline() ? R.string.my_songs : R.string.mode);
        showStats();
        startTimes = new LinkedHashMap<>();
        previews = new LinkedHashMap<>();
        if (offline()) {
            Map<String, String> files = new LinkedHashMap<>();
            for (MySong song : MySong.load(preferences())) {
                startTimes.put(song.name, song.start);
                files.put(song.name, new File(getFilesDir(), song.file).getPath());
            }
            songsReady(files);
            return;
        }
        binding.tvFeedback.setText(R.string.loading);
        setButtonsEnabled(false);

        new Thread(() -> {
            Map<String, String> found = new LinkedHashMap<>();
            try {
                StringBuilder ids = new StringBuilder();
                for (Long id : SONGS.keySet()) {
                    if (ids.length() > 0) ids.append(',');
                    ids.append(id);
                }
                String answer = download("https://itunes.apple.com/lookup?id=" + ids + "&country=si");
                JSONArray results = new JSONObject(answer).getJSONArray("results");

                for (int i = 0; i < results.length(); i++) {
                    JSONObject result = results.getJSONObject(i);
                    String name = SONGS.get(result.optLong("trackId"));
                    String url = result.optString("previewUrl");
                    if (name != null && !url.isEmpty()) found.put(name, url);
                }
            } catch (Exception e) {
                // No internet or a bad answer: "found" stays empty
            }

            runOnUiThread(() -> {
                // Stop if this screen was closed, or the player switched to their own songs in the meantime
                if (isDestroyed() || offline()) return;
                songsReady(found);
            });
        }).start();
    }

    // Reads the whole answer of an internet address as text
    private static String download(String address) throws IOException {
        try (InputStream input = new URL(address).openStream()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            return bytes.toString("UTF-8");
        }
    }

    private void songsReady(Map<String, String> found) {
        previews = found;
        if (previews.isEmpty()) {
            setButtonsEnabled(false);
            binding.tvFeedback.setText(offline() ? R.string.no_songs : R.string.no_internet);
            binding.btnPlay.setEnabled(!offline()); // online: pressing play tries again
        } else {
            setButtonsEnabled(true);
            // Continue the saved round, or start a new one if there is none
            if (previews.containsKey(currentSong)) showRound();
            else newRound();
        }
    }

    // The names of all songs in the current mode
    private Collection<String> songNames() {
        return offline() ? startTimes.keySet() : SONGS.values();
    }

    // Each mode has its own saved round and statistics
    private void switchMode() {
        stopSong();
        saveGame();
        preferences().edit().putBoolean("offline", !offline()).apply();
        previews = new LinkedHashMap<>();
        startTimes = new LinkedHashMap<>();
        loadStats();
        loadGame();
        showRound();
        loadSongs();
    }

    private void showMySongs() {
        List<MySong> songs = MySong.load(preferences());
        String[] rows = new String[songs.size()];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = songs.get(i).name + "  (" + songs.get(i).start + " s)";
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.my_songs)
                .setPositiveButton(R.string.add_song, (d, w) -> pickFile.launch(new String[]{"audio/mpeg"}))
                .setNegativeButton("✕", null);
        if (songs.isEmpty()) dialog.setMessage(R.string.no_songs);
        else dialog.setItems(rows, (d, i) -> editSong(songs.get(i), null));
        dialog.show();
    }

    // Reads the artist and title from the chosen mp3, then lets the player correct them
    private void addSong(Uri uri) {
        MediaMetadataRetriever info = new MediaMetadataRetriever();
        try {
            info.setDataSource(this, uri);
            String artist = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            String title = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
            String file = "song_" + System.currentTimeMillis() + ".mp3";
            String name = (artist == null ? "" : artist) + " - " + (title == null ? "" : title);
            editSong(new MySong(file, name, 0), uri);
        } catch (Exception e) {
            Toast.makeText(this, R.string.bad_file, Toast.LENGTH_LONG).show();
        } finally {
            release(info);
        }
    }

    private EditText field(int hintText, String value) {
        EditText field = new EditText(this);
        field.setHint(hintText);
        field.setText(value);
        field.setSingleLine();
        return field;
    }

    // The form for a new song (newFile is the chosen mp3) or a saved one (newFile is null)
    private void editSong(MySong song, Uri newFile) {
        EditText artist = field(R.string.artist, Game.artistOf(song.name));
        EditText title = field(R.string.song_title, Game.titleOf(song.name));
        EditText start = field(R.string.start_second, String.valueOf(song.start));
        start.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextView startLabel = new TextView(this);
        startLabel.setText(R.string.start_second);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int space = (int) (20 * getResources().getDisplayMetrics().density);
        form.setPadding(space, 0, space, 0);
        for (View view : Arrays.asList(artist, title, startLabel, start)) form.addView(view);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.song_details)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton("✕", null);
        if (newFile == null) builder.setNeutralButton(R.string.delete, (d, w) -> deleteSong(song));
        AlertDialog dialog = builder.show();

        // Set after show(), so the form stays open when something is filled in wrong
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String artistText = artist.getText().toString();
            String titleText = title.getText().toString();
            String name = MySong.songName(artistText, titleText);
            Integer second = toNumber(start.getText().toString());
            List<MySong> others = without(song.file);
            File path = new File(getFilesDir(), song.file);

            int error = 0;
            if (artistText.trim().isEmpty() || titleText.trim().isEmpty()) {
                error = R.string.fill_names;
            } else if (others.stream().anyMatch(o -> Game.simplify(o.name).equals(Game.simplify(name)))) {
                error = R.string.duplicate_song;
            } else if (second == null || second * 1000L >= length(newFile != null ? newFile : Uri.fromFile(path))) {
                error = R.string.bad_start;
            } else if (newFile != null && !copySong(newFile, path)) {
                error = R.string.bad_file;
            }

            if (error != 0) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            } else {
                stopSong();
                others.add(new MySong(song.file, name, second));
                MySong.save(preferences(), others);
                dialog.dismiss();
                loadSongs();
            }
        });
    }

    // null if the text is not a whole number
    private static Integer toNumber(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // All saved songs except the one kept in this file
    private List<MySong> without(String file) {
        List<MySong> songs = MySong.load(preferences());
        songs.removeIf(song -> song.file.equals(file));
        return songs;
    }

    // How long an audio file is, in milliseconds. 0 if it can not be read
    private long length(Uri uri) {
        MediaMetadataRetriever info = new MediaMetadataRetriever();
        try {
            info.setDataSource(this, uri);
            String duration = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return duration == null ? 0 : Long.parseLong(duration);
        } catch (Exception e) {
            return 0;
        } finally {
            release(info);
        }
    }

    private static void release(MediaMetadataRetriever info) {
        try {
            info.release();
        } catch (IOException e) {
            // Nothing to do: the file was already read
        }
    }

    // Keeps a copy inside the app, so the song still works if the original is moved or deleted
    // shortcut: copies on the screen thread; move to a second thread if big files make the app stutter
    private boolean copySong(Uri from, File to) {
        try (InputStream input = getContentResolver().openInputStream(from)) {
            Files.copy(input, to.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            to.delete();
            return false;
        }
    }

    private void deleteSong(MySong song) {
        stopSong();
        MySong.save(preferences(), without(song.file));
        new File(getFilesDir(), song.file).delete();
        loadSongs();
    }

    private void setButtonsEnabled(boolean enabled) {
        binding.btnPlay.setEnabled(enabled);
        binding.btnSkip.setEnabled(enabled);
        binding.btnGuess.setEnabled(enabled);
    }

    // Runs when the player leaves the app
    @Override
    protected void onStop() {
        super.onStop();
        stopSong();
        saveGame();
    }

    // Picks a song that was not played yet and starts a new round
    private void newRound() {
        stopSong();

        List<String> unused = new ArrayList<>(previews.keySet());
        unused.removeAll(usedSongs);
        if (unused.isEmpty()) {
            // Every song was played, so start again (but not with the same song twice in a row)
            usedSongs.clear();
            unused = new ArrayList<>(previews.keySet());
            if (unused.size() > 1) unused.remove(currentSong);
        }
        currentSong = unused.get(new Random().nextInt(unused.size()));
        usedSongs.add(currentSong);

        attempt = 0;
        roundOver = false;
        won = false;
        guesses.clear();
        binding.etGuess.setText("");
        showRound();
        saveGame();
    }

    // Draws the current round on the screen: guess boxes, bar, message and button
    private void showRound() {
        TextView[] boxes = guessBoxes();
        for (int i = 0; i < boxes.length; i++) {
            TextView box = boxes[i];
            if (i >= guesses.size()) {
                box.setText("");
                box.setBackgroundResource(R.drawable.box_empty);
            } else if (guesses.get(i).equals(SKIPPED)) {
                box.setText(SKIPPED);
                box.setBackgroundResource(R.drawable.box_secondary);
            } else if (won && i == guesses.size() - 1) {
                box.setText(guesses.get(i) + "  ✓");
                box.setBackgroundResource(R.drawable.box_primary);
            } else if (Game.isRightArtist(guesses.get(i), currentSong, songNames())) {
                box.setText(guesses.get(i) + "  ♪");
                box.setBackgroundResource(R.drawable.box_artist);
            } else {
                box.setText(guesses.get(i) + "  ✗");
                box.setBackgroundResource(R.drawable.box_secondary);
            }
        }

        int left = CLIP_SECONDS.size() - attempt;
        String feedback;
        if (won) feedback = getString(R.string.correct, currentSong);
        else if (roundOver) feedback = getString(R.string.answer, currentSong);
        else if (guesses.isEmpty()) feedback = getString(R.string.start_hint);
        else if (guesses.get(guesses.size() - 1).equals(SKIPPED)) feedback = getString(R.string.skipped, left);
        else feedback = getString(R.string.wrong, left);
        binding.tvFeedback.setText(feedback);

        binding.pbClip.setProgress(attempt + 1);
        binding.btnGuess.setText(roundOver ? R.string.next_song : R.string.guess);
        binding.btnShare.setVisibility(roundOver ? View.VISIBLE : View.GONE);
        showStats();
    }

    // Opens Android's "share" window, so the player can pick an app to send the result with
    private void shareResult() {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, Game.shareText(guesses, won, currentSong, songNames()));
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    private void playSong() {
        if (previews.isEmpty()) {
            loadSongs();
            return;
        }
        stopSong();

        MediaPlayer newPlayer = new MediaPlayer();
        player = newPlayer;
        binding.btnPlay.setText(R.string.playing);

        float volume = binding.sbVolume.getProgress() / 100f;
        newPlayer.setVolume(volume, volume);

        // The song first has to load. Then it jumps to its start second, and then it plays
        Integer start = startTimes.get(currentSong);
        int begin = (start == null ? 0 : start) * 1000;
        newPlayer.setOnPreparedListener(p -> newPlayer.seekTo((long) begin, MediaPlayer.SEEK_CLOSEST));
        newPlayer.setOnSeekCompleteListener(p -> {
            newPlayer.start();
            // While guessing, play only a short clip. After the round, play the whole preview.
            if (!roundOver) {
                // Sound can start a bit late on slow internet, so check how much of the song
                // has really played instead of counting time on a clock
                int end = begin + CLIP_SECONDS.get(attempt) * 1000;
                timer.post(new Runnable() {
                    @Override
                    public void run() {
                        if (newPlayer.getCurrentPosition() >= end) stopSong();
                        else timer.postDelayed(this, 20);
                    }
                });
            }
        });
        newPlayer.setOnCompletionListener(p -> stopSong()); // the preview reached its end
        newPlayer.setOnErrorListener((p, what, extra) -> {
            stopSong();
            binding.tvFeedback.setText(offline() ? R.string.bad_file : R.string.no_internet);
            return true;
        });
        try {
            newPlayer.setDataSource(previews.get(currentSong));
            newPlayer.prepareAsync();
        } catch (IOException e) {
            stopSong();
            binding.tvFeedback.setText(R.string.bad_file);
        }
    }

    private void stopSong() {
        timer.removeCallbacksAndMessages(null);
        if (player != null) player.release();
        player = null;
        binding.btnPlay.setText(R.string.play);
    }

    private void checkGuess() {
        String guess = binding.etGuess.getText().toString();
        if (guess.trim().isEmpty()) return;

        binding.etGuess.dismissDropDown(); // closes the list of suggestions
        stopSong();
        binding.etGuess.setText("");
        guesses.add(guess);

        if (Game.isCorrect(guess, currentSong)) {
            endRound(true);
            hideKeyboard();
            showWinPopup();
        } else {
            vibrate();
            if (attempt == CLIP_SECONDS.size() - 1) {
                endRound(false); // that was the last attempt
            } else {
                attempt++;
            }
        }
        showRound();
        saveGame();
    }

    // The window that pops up after a correct guess
    private void showWinPopup() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.win_title)
                .setMessage(getString(R.string.win_message, currentSong, CLIP_SECONDS.get(attempt)))
                .setPositiveButton(R.string.next_song, (d, w) -> newRound())
                .setNeutralButton(R.string.share, (d, w) -> shareResult())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // A short buzz of 200 milliseconds
    private void vibrate() {
        Vibrator vibrator = getSystemService(Vibrator.class);
        vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    private void hideKeyboard() {
        binding.etGuess.clearFocus();
        WindowCompat.getInsetsController(getWindow(), binding.etGuess).hide(WindowInsetsCompat.Type.ime());
    }

    // Uses up one attempt to hear a longer clip. After the round, moves to the next song
    private void skipSong() {
        if (roundOver) {
            newRound();
            return;
        }
        stopSong();
        guesses.add(SKIPPED);
        if (attempt == CLIP_SECONDS.size() - 1) {
            endRound(false); // that was the last attempt
        } else {
            attempt++;
        }
        showRound();
        saveGame();
    }

    private void endRound(boolean isWin) {
        roundOver = true;
        won = isWin;
        played++;
        if (won) {
            wins++;
            streak++;
            winSeconds += CLIP_SECONDS.get(attempt);
            if (streak > record) record = streak;
        } else {
            streak = 0;
        }
        saveStats();
        showStats();
    }

    // The six boxes where guesses are written
    private TextView[] guessBoxes() {
        return new TextView[]{
                binding.tvGuess1, binding.tvGuess2, binding.tvGuess3,
                binding.tvGuess4, binding.tvGuess5, binding.tvGuess6
        };
    }

    private void showStats() {
        int winRate = played > 0 ? wins * 100 / played : 0;
        float average = wins > 0 ? (float) winSeconds / wins : 0f;

        binding.tvStreak.setText(getString(R.string.stat_streak, streak));
        binding.tvRecord.setText(getString(R.string.stat_record, record));
        binding.tvWinRate.setText(getString(R.string.stat_win_rate, winRate));
        binding.tvAverage.setText(getString(R.string.stat_average, average));
    }

    // SharedPreferences keeps small values on the phone, even after the app is closed
    private SharedPreferences preferences() {
        return getSharedPreferences("game", MODE_PRIVATE);
    }

    // The round and statistics of the current mode ("game" also holds the settings)
    private SharedPreferences modeData() {
        return offline() ? getSharedPreferences("offline", MODE_PRIVATE) : preferences();
    }

    private void loadStats() {
        SharedPreferences saved = modeData();
        streak = saved.getInt("streak", 0);
        record = saved.getInt("record", 0);
        played = saved.getInt("played", 0);
        wins = saved.getInt("wins", 0);
        winSeconds = saved.getInt("winSeconds", 0);
    }

    private void saveStats() {
        modeData().edit()
                .putInt("streak", streak)
                .putInt("record", record)
                .putInt("played", played)
                .putInt("wins", wins)
                .putInt("winSeconds", winSeconds)
                .apply();
    }

    // Saves the current round and the volume
    private void saveGame() {
        preferences().edit().putInt("volume", binding.sbVolume.getProgress()).apply();
        modeData().edit()
                .putString("song", currentSong)
                .putInt("attempt", attempt)
                .putBoolean("roundOver", roundOver)
                .putBoolean("won", won)
                .putString("guesses", String.join("\n", guesses)) // one guess per line
                .putStringSet("usedSongs", new HashSet<>(usedSongs)) // a copy, because usedSongs changes later
                .putString("typed", binding.etGuess.getText().toString())
                .apply();
    }

    private void loadGame() {
        SharedPreferences saved = modeData();
        currentSong = saved.getString("song", "");
        attempt = saved.getInt("attempt", 0);
        roundOver = saved.getBoolean("roundOver", false);
        won = saved.getBoolean("won", false);
        guesses.clear();
        for (String guess : saved.getString("guesses", "").split("\n")) {
            if (!guess.isEmpty()) guesses.add(guess);
        }
        usedSongs.clear();
        usedSongs.addAll(saved.getStringSet("usedSongs", new HashSet<>()));
        binding.etGuess.setText(saved.getString("typed", ""), false); // false: don't open suggestions
        binding.sbVolume.setProgress(preferences().getInt("volume", 70));
    }

    private void applyTheme(boolean dark) {
        AppCompatDelegate.setDefaultNightMode(
                dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    // The menu that opens from the top right button
    private void showMenu() {
        PopupMenuBinding menu = PopupMenuBinding.inflate(getLayoutInflater());
        int width = (int) (260 * getResources().getDisplayMetrics().density);
        PopupWindow popup = new PopupWindow(menu.getRoot(), width, -2, true); // -2 means "as tall as the content"
        menu.tvUsername.setText(preferences().getString("name", getString(R.string.default_name)));

        menu.btnProfile.setOnClickListener(v -> {
            popup.dismiss();
            changeName();
        });
        menu.btnMode.setText(offline() ? R.string.online_mode : R.string.my_songs_mode);
        menu.btnMode.setOnClickListener(v -> {
            popup.dismiss();
            switchMode();
        });
        menu.btnSongs.setOnClickListener(v -> {
            popup.dismiss();
            if (offline()) {
                showMySongs();
                return;
            }
            String list = String.join("\n", SONGS.values());
            new AlertDialog.Builder(this).setTitle(R.string.songs).setMessage(list)
                    .setPositiveButton("✕", null).show();
        });
        menu.btnTheme.setOnClickListener(v -> {
            popup.dismiss();
            // Switch between the dark and light colors, and remember the choice
            int nightFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean isDark = nightFlags == Configuration.UI_MODE_NIGHT_YES;
            preferences().edit().putBoolean("darkTheme", !isDark).apply();
            applyTheme(!isDark);
        });
        menu.btnLanguage.setOnClickListener(v -> {
            popup.dismiss();
            chooseLanguage();
        });
        popup.showAsDropDown(binding.btnMenu);
    }

    // Changes the language of the whole app. Texts come from values (English) or values-hr (Croatian)
    private void chooseLanguage() {
        String[] names = {"Hrvatski", "English"};
        String[] codes = {"hr", "en"};

        new AlertDialog.Builder(this)
                .setTitle(R.string.language)
                .setItems(names, (d, choice) -> AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(codes[choice])))
                .show();
    }

    private void changeName() {
        EditText input = new EditText(this);
        input.setText(preferences().getString("name", getString(R.string.default_name)));

        new AlertDialog.Builder(this)
                .setTitle(R.string.profile)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) ->
                        preferences().edit().putString("name", input.getText().toString()).apply())
                .show();
    }
}
