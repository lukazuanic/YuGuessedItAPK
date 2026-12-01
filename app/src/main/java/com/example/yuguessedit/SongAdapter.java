package com.example.yuguessedit;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Filter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

// The list under the typing box. Android's own list does not know that "c" can mean "č",
// so we replace its filter (the part that decides what to show) with our own suggestions
public class SongAdapter extends ArrayAdapter<String> {
    private final Supplier<Collection<String>> songs;

    SongAdapter(Context context, Supplier<Collection<String>> songs) {
        super(context, android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        this.songs = songs;
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence typed) {
                List<String> found = Game.suggestions(typed == null ? "" : typed.toString(), songs.get());
                FilterResults results = new FilterResults();
                results.values = found;
                results.count = found.size();
                return results;
            }

            @Override
            protected void publishResults(CharSequence typed, FilterResults results) {
                clear();
                for (Object song : (List<?>) results.values) add(song.toString());
            }
        };
    }
}
