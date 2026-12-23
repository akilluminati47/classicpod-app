package com.akilluminati47.upod;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Search menu. The phone's keyboard types into a field that isn't seen; the words show in the title of the
 * player's screen and the songs found show below it, in whichever style is chosen.
 */
final class Search {
    private static final int LONGEST_TITLE = 14;

    private final MainActivity act;
    private final EditText input;
    private List<Song> songs = Collections.emptyList();
    private List<String> rows = Collections.emptyList();
    private boolean looking;

    Search(MainActivity act) {
        this.act = act;
        this.input = new EditText(act);
        this.input.setSingleLine(true);
        this.input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        // Without these the keyboard would cover the whole screen when the phone is sideways.
        this.input.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        this.input.setHint("Search");
        this.input.setAlpha(0.0f);
        this.input.setVisibility(View.GONE);
        this.input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                look(0);
            }
        });
        this.input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView view, int action, KeyEvent event) {
                if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) {
                    keyboard(false);
                }
                return true;
            }
        });
        ((ViewGroup) act.findViewById(android.R.id.content)).addView(this.input, new FrameLayout.LayoutParams(8, 8));
    }

    private InputMethodManager keyboards() {
        return (InputMethodManager) this.act.getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private void keyboard(boolean show) {
        if (show) {
            this.input.setVisibility(View.VISIBLE);
            // It can only take the keyboard once it has been laid out.
            this.input.post(new Runnable() {
                @Override
                public void run() {
                    if (input.getVisibility() == View.VISIBLE && input.requestFocus()) {
                        keyboards().showSoftInput(input, 0);
                    }
                }
            });
        } else {
            keyboards().hideSoftInputFromWindow(this.input.getWindowToken(), 0);
        }
    }

    /** Starts a new search and brings up the keyboard. */
    void begin() {
        this.input.setText("");
        edit();
    }

    /** Brings the keyboard back to change the words. */
    void edit() {
        this.input.setSelection(this.input.length());
        keyboard(true);
    }

    void close() {
        if (this.input.getVisibility() == View.VISIBLE) {
            keyboard(false);
            this.input.clearFocus();
            this.input.setVisibility(View.GONE);
        }
    }

    String typed() {
        return this.input.getText().toString();
    }

    /** Puts back a search after the phone was turned, with the same row selected. */
    void restore(String typed, int row) {
        this.input.setText(typed);
        look(row);
    }

    /** Searches again, because the words or the library changed. */
    void look(final int row) {
        this.looking = true;
        this.act.searchTyped();
        Finder.find(typed(), this.act.library(), new Finder.Ready() {
            @Override
            public void onFound(List<Finder.Hit> hits) {
                looking = false;
                songs = new ArrayList<>(hits.size());
                rows = new ArrayList<>(hits.size());
                for (Finder.Hit hit : hits) {
                    songs.add(hit.song);
                    rows.add(hit.label);
                }
                act.searchFound(row);
            }
        });
    }

    String title() {
        String typed = typed();
        if (typed.trim().isEmpty()) {
            return "Search";
        }
        // Keep the end in sight while typing something long.
        return "Search: " + (typed.length() > LONGEST_TITLE ? "\u2026" + typed.substring(typed.length() - LONGEST_TITLE + 1) : typed);
    }

    List<String> rows() {
        return this.rows;
    }

    List<Song> songs() {
        return this.songs;
    }

    /** What the screen says when there are no rows. */
    String empty() {
        if (typed().trim().isEmpty()) {
            return "";
        }
        return this.looking || Library.loading() ? "Searching\u2026" : "Nothing found";
    }
}
