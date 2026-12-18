package io.github.simoniusss.leafbound;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.*;

import org.json.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class LibraryActivity extends AppCompatActivity {
    static final String FEED =
            "https://raw.githubusercontent.com/Simoniusss/Leafbound/android-downloads/index.html";
    Shelf shelf;
    LinearLayout root;
    private LinearLayout list;
    private TextView status;
    private boolean offline;
    private int page, screen;
    private String search = "";
    private Reader reader;
    private Runnable back;
    private final SharedPreferences.OnSharedPreferenceChangeListener observer =
            (p, k) -> {
                if (k != null && (k.startsWith("dirty") || k.equals("expired"))) updateStatus();
            };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        root = column();
        setContentView(root);
        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    var bars =
                            insets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.ime()
                                            | WindowInsetsCompat.Type.displayCutout());
                    view.setPadding(
                            bars.left + dp(18),
                            bars.top + dp(10),
                            bars.right + dp(18),
                            bars.bottom + dp(6));
                    return insets;
                });
        shelf = new Shelf(this);
        getPreferences(MODE_PRIVATE).edit().clear().apply();
        shelf.prefs.registerOnSharedPreferenceChangeListener(observer);
        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {
                            public void handleOnBackPressed() {
                                back.run();
                            }
                        });
        if (shelf.connected()) {
            offline = !shelf.ids("book").isEmpty();
            if (!shelf.ids("dirty").isEmpty()) SyncJob.schedule(this);
            library();
        } else login();
    }

    @Override
    protected void onDestroy() {
        shelf.prefs.unregisterOnSharedPreferenceChangeListener(observer);
        reset();
        super.onDestroy();
    }

    void reset() {
        screen++;
        if (reader != null) reader.close();
        reader = null;
        status = null;
        root.removeAllViews();
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row(ViewGroup parent) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l, -1, -2);
        return l;
    }

    void stretch(View v) {
        v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
    }

    ScrollView scroll(View child) {
        ScrollView s = new ScrollView(this);
        s.addView(child, -1, -2);
        root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        return s;
    }

    TextView label(ViewGroup parent, String value, int size) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(getColor(R.color.ink));
        t.setPadding(dp(4), dp(6), dp(4), dp(6));
        if (size >= 24) t.setTypeface(Typeface.SERIF);
        parent.addView(t);
        return t;
    }

    MaterialButton button(ViewGroup parent, String text, boolean filled, Runnable action) {
        MaterialButton b =
                new MaterialButton(
                        this,
                        null,
                        filled
                                ? com.google.android.material.R.attr.materialButtonStyle
                                : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        b.setMinimumHeight(dp(48));
        b.setMinWidth(dp(46));
        b.setPaddingRelative(dp(14), 0, dp(14), 0);
        parent.addView(b);
        return b;
    }

    private TextInputEditText input(ViewGroup parent, String name, int type) {
        TextInputLayout box = new TextInputLayout(this);
        box.setHint(name);
        TextInputEditText edit = new TextInputEditText(box.getContext());
        edit.setSingleLine();
        edit.setInputType(InputType.TYPE_CLASS_TEXT | type);
        box.addView(edit, -1, -2);
        box.setPadding(0, dp(8), 0, dp(6));
        parent.addView(box, -1, -2);
        return edit;
    }

    void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private void external(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            toast("Install Obtainium or a browser to open this link.");
        }
    }

    private void about() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Leafbound 0.3.0")
                .setMessage(getString(R.string.privacy) + "\n\n" + getString(R.string.license))
                .setNeutralButton(
                        R.string.powered,
                        (d, i) -> external("https://github.com/bookorbit/bookorbit"))
                .setPositiveButton(
                        R.string.source,
                        (d, i) ->
                                external(
                                        "https://github.com/Simoniusss/Leafbound/tree/leafbound-0.3.0"))
                .show();
    }

    private void login() {
        reset();
        back = shelf.connected() ? this::library : this::finish;
        LinearLayout form = column();
        scroll(form);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.leafbound);
        form.addView(logo, dp(72), dp(72));
        label(form, "Leafbound", 38);
        label(form, getString(R.string.intro), 16);
        TextInputEditText address = input(form, "HTTPS server", InputType.TYPE_TEXT_VARIATION_URI);
        address.setText(shelf.origin());
        address.setEnabled(!shelf.connected());
        TextInputEditText name = input(form, "Username", InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        TextInputEditText password =
                input(form, "Password", InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSaveEnabled(false);
        TextView message = label(form, "Use a local Leafbound account.", 14);
        MaterialButton connect = button(form, "Sign in", true, () -> {});
        connect.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        connect.setOnClickListener(
                v -> {
                    String url = address.getText().toString(),
                            user = name.getText().toString().trim();
                    String secret = password.getText().toString();
                    if (user.isEmpty() || secret.isEmpty()) {
                        message.setText(R.string.required);
                        return;
                    }
                    password.setText("");
                    connect.setEnabled(false);
                    message.setText(R.string.checking);
                    run(
                            Shelf.NETWORK,
                            () -> {
                                shelf.signIn(url, user, secret);
                                return true;
                            },
                            ok -> {
                                offline = !shelf.ids("book").isEmpty();
                                library();
                            },
                            error -> {
                                connect.setEnabled(true);
                                message.setText(
                                        error instanceof SecurityException
                                                ? "Reconnect to the same server and account."
                                                : "Check the HTTPS address, certificate and login"
                                                      + " details.");
                            });
                });
        if (shelf.connected()) button(form, "Back to library", false, this::library);
        button(form, "Add to Obtainium", false, this::obtainium);
        button(form, getString(R.string.legal), false, this::about);
    }

    private void obtainium() {
        external("obtainium://add/" + Uri.encode(FEED));
    }

    private void menu() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Leafbound")
                .setItems(
                        new String[] {
                            "Sync progress",
                            "Sign in again",
                            "Add to Obtainium",
                            getString(R.string.legal),
                            "Sign out"
                        },
                        (d, i) -> {
                            switch (i) {
                                case 0:
                                    sync();
                                    break;
                                case 1:
                                    login();
                                    break;
                                case 2:
                                    obtainium();
                                    break;
                                case 3:
                                    about();
                                    break;
                                case 4:
                                    signOut();
                                    break;
                            }
                        })
                .show();
    }

    private void signOut() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove this library?")
                .setMessage(
                        "All downloads and unsynced positions will be deleted from this device."
                            + " Pending updates: "
                                + shelf.ids("dirty").size())
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Sign out",
                        (d, i) -> {
                            reset();
                            back = () -> {};
                            label(root, "Signing out…", 18);
                            run(
                                    Shelf.NETWORK,
                                    shelf::forget,
                                    revoked -> {
                                        if (!revoked)
                                            toast(
                                                    "Signed out locally. Revoke this session on"
                                                        + " your server.");
                                        search = "";
                                        page = 0;
                                        login();
                                    },
                                    error -> {
                                        toast(
                                                "Could not clear storage. Clear app data in Android"
                                                    + " settings.");
                                        library();
                                    });
                        })
                .show();
    }

    private void sync() {
        status.setText(R.string.syncing);
        run(
                Shelf.NETWORK,
                () -> {
                    Api api = shelf.api();
                    for (int id : shelf.ids("book")) shelf.sync(api, id);
                    return true;
                },
                ok -> library(),
                error -> {
                    updateStatus();
                    problem(error);
                });
    }

    private void updateStatus() {
        if (status == null) return;
        int n = shelf.ids("dirty").size();
        status.setText(
                shelf.prefs.getBoolean("expired", false)
                        ? "Sync paused · Sign in again from Menu"
                        : n > 0 ? n + " pending · Syncs when connected" : shelf.origin());
    }

    void library() {
        reset();
        back = this::finish;
        LinearLayout header = row(root);
        stretch(label(header, "Leafbound", 30));
        button(header, "Menu", false, this::menu);
        status = label(root, "", 13);
        updateStatus();
        LinearLayout tabs = row(root);
        stretch(button(tabs, "Library", !offline, () -> switchTab(false)));
        stretch(button(tabs, "Downloads", offline, () -> switchTab(true)));
        list = column();
        if (!offline) {
            LinearLayout bar = row(root);
            TextInputEditText query =
                    input(bar, "Title or author", InputType.TYPE_TEXT_VARIATION_NORMAL);
            stretch(bar.getChildAt(0));
            query.setText(search);
            Runnable find =
                    () -> {
                        search = query.getText().toString().trim();
                        page = 0;
                        library();
                    };
            button(bar, "Search", false, find);
            query.setOnEditorActionListener(
                    (v, i, e) -> {
                        find.run();
                        return true;
                    });
        }
        scroll(list);
        if (offline) downloads();
        else browse();
    }

    private void switchTab(boolean local) {
        offline = local;
        page = 0;
        library();
    }

    private void downloads() {
        List<Integer> ids = shelf.ids("book");
        if (ids.isEmpty()) label(list, "Download an EPUB or PDF from Library to read offline.", 18);
        if (page * 20 >= ids.size()) page = 0;
        for (int i = page * 20; i < Math.min(ids.size(), page * 20 + 20); i++) {
            try {
                item(new JSONObject(shelf.prefs.getString("book" + ids.get(i), "")));
            } catch (JSONException e) {
                label(list, "Unreadable download", 15);
            }
        }
        navigation(ids.size());
    }

    private void browse() {
        LinearProgressIndicator progress = new LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        list.addView(progress, -1, -2);
        String term = search;
        int index = page;
        run(
                Shelf.NETWORK,
                () -> shelf.api().books(term, index),
                result -> {
                    list.removeAllViews();
                    try {
                        JSONArray books = result.getJSONArray("items");
                        for (int i = 0; i < books.length(); i++) {
                            JSONObject book = books.getJSONObject(i);
                            JSONArray files = book.getJSONArray("files");
                            boolean supported = false;
                            for (int f = 0; f < files.length(); f++) {
                                JSONObject file = files.getJSONObject(f);
                                String format = file.optString("format", "");
                                if (!format.equalsIgnoreCase("epub")
                                        && !format.equalsIgnoreCase("pdf")) continue;
                                supported = true;
                                item(
                                        new JSONObject()
                                                .put("id", file.getInt("id"))
                                                .put("pdf", format.equalsIgnoreCase("pdf"))
                                                .put(
                                                        "title",
                                                        book.isNull("title")
                                                                ? "Untitled"
                                                                : book.getString("title"))
                                                .put(
                                                        "author",
                                                        authors(book.getJSONArray("authors"))));
                            }
                            if (!supported)
                                label(list, book.optString("title") + " · Unsupported format", 15);
                        }
                        if (books.length() == 0) label(list, "No books found", 18);
                        navigation(result.getInt("total"));
                    } catch (JSONException e) {
                        problem(e);
                    }
                },
                error -> {
                    list.removeAllViews();
                    label(list, "Library unavailable. Your downloads are still here.", 18);
                    button(list, "Retry", false, this::library);
                    problem(error);
                });
    }

    private String authors(JSONArray names) throws JSONException {
        StringJoiner joined = new StringJoiner(", ");
        for (int i = 0; i < names.length(); i++) joined.add(names.getString(i));
        return joined.length() == 0 ? "Unknown author" : joined.toString();
    }

    private void navigation(int total) {
        if (total <= 20) return;
        LinearLayout nav = row(list);
        button(
                        nav,
                        "Previous",
                        false,
                        () -> {
                            page--;
                            library();
                        })
                .setEnabled(page > 0);
        stretch(label(nav, " " + (page + 1), 16));
        button(
                        nav,
                        "Next",
                        false,
                        () -> {
                            page++;
                            library();
                        })
                .setEnabled((page + 1) * 20 < total);
    }

    private void item(JSONObject book) throws JSONException {
        int id = book.getInt("id");
        boolean local = shelf.prefs.contains("book" + id);
        TextView title = label(list, book.getString("title"), 22);
        title.setTypeface(Typeface.SERIF);
        title.setPadding(dp(4), dp(20), dp(4), 0);
        if (local) {
            LinearProgressIndicator progress = new LinearProgressIndicator(this);
            progress.setMax(100);
            progress.setProgress((int) Math.round(shelf.position(id).optDouble("percentage", 0)));
            list.addView(progress, -1, -2);
        }
        label(
                list,
                book.optString("author")
                        + "   ·   "
                        + (book.getBoolean("pdf") ? "PDF" : "EPUB")
                        + (local
                                ? "   ·   "
                                        + Math.round(shelf.position(id).optDouble("percentage", 0))
                                        + "%"
                                : ""),
                14);
        LinearLayout actions = row(list);
        if (local) {
            button(actions, "Read", true, () -> open(book));
            button(
                    actions,
                    "Remove",
                    false,
                    () -> {
                        if (shelf.prefs.contains("dirty" + id)) {
                            toast("Sync this book before removing it.");
                            return;
                        }
                        run(
                                Shelf.NETWORK,
                                () -> {
                                    shelf.remove(id);
                                    return true;
                                },
                                ok -> library(),
                                this::problem);
                    });
        } else {
            MaterialButton download = button(actions, "Download", true, () -> {});
            download.setOnClickListener(
                    v -> {
                        download.setEnabled(false);
                        download.setText(R.string.downloading);
                        run(
                                Shelf.NETWORK,
                                () -> {
                                    shelf.download(book);
                                    return true;
                                },
                                ok -> switchTab(true),
                                error -> {
                                    download.setEnabled(true);
                                    download.setText(R.string.retry);
                                    problem(error);
                                });
                    });
        }
        View rule = new View(this);
        rule.setBackgroundColor(getColor(R.color.container));
        list.addView(rule, -1, dp(1));
    }

    private void open(JSONObject book) {
        reset();
        back = this::library;
        reader = new Reader(this, book);
        reader.open();
    }

    void problem(Exception error) {
        if (error instanceof Api.HttpError http && http.code == 401) {
            shelf.prefs.edit().putBoolean("expired", true).apply();
            toast("Sign in again from Menu to resume sync.");
        } else if (error instanceof Api.HttpError http && http.code == 403)
            toast("Check your library and download permissions.");
        else if (error instanceof SecurityException)
            toast("Library identity changed. Check your server.");
        else
            toast(
                    "Could not complete the request. Check the connection, file format and free"
                        + " space.");
    }

    <T> void run(
            Executor executor, Callable<T> task, Consumer<T> success, Consumer<Exception> fail) {
        int generation = screen;
        executor.execute(
                () -> {
                    try {
                        T result = task.call();
                        runOnUiThread(
                                () -> {
                                    if (screen == generation) success.accept(result);
                                });
                    } catch (Exception e) {
                        runOnUiThread(
                                () -> {
                                    if (screen == generation) fail.accept(e);
                                });
                    }
                });
    }
}
