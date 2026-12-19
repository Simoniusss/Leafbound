package io.github.simoniusss.leafbound;

import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.*;

final class Reader {
    private final LibraryActivity ui;
    private final Shelf shelf;
    private final int id;
    private final boolean pdf;
    private final String title;
    private volatile boolean closed;
    private Document doc;
    private int index, revision;
    private MaterialButton prev, next, counter;
    private TextView text;
    private ImageView image;
    private ScrollView scroll;

    Reader(LibraryActivity ui, JSONObject book) {
        this.ui = ui;
        shelf = ui.shelf;
        id = book.optInt("id");
        pdf = book.optBoolean("pdf");
        title = book.optString("title");
    }

    void open() {
        LinearLayout header = ui.row(ui.root);
        ui.button(header, "Back", false, ui::library);
        TextView heading = ui.label(header, title, 16);
        heading.setMaxLines(2);
        ui.stretch(heading);
        if (!pdf) {
            ui.button(
                    header,
                    "Aa",
                    false,
                    () ->
                            new MaterialAlertDialogBuilder(ui)
                                    .setTitle("Type size")
                                    .setItems(
                                            new String[] {
                                                "Small", "Regular", "Large", "Extra large"
                                            },
                                            (d, i) -> {
                                                int size = 17 + 3 * i;
                                                shelf.prefs.edit().putInt("size", size).apply();
                                                if (text != null) text.setTextSize(size);
                                            })
                                    .show());
        }
        TextView state = ui.label(ui.root, "Opening download…", 13);
        ui.run(
                Shelf.DISK,
                () -> {
                    doc = new Document(shelf.file(id), pdf);
                    return shelf.position(id);
                },
                pos -> {
                    index = Position.page(pos, doc.count, pdf);
                    if (pdf) {
                        image = new ImageView(ui);
                        image.setAdjustViewBounds(true);
                        scroll = ui.scroll(image);
                    } else {
                        text = new TextView(ui);
                        text.setTextSize(shelf.prefs.getInt("size", 20));
                        text.setTypeface(Typeface.SERIF);
                        text.setTextColor(ui.getColor(R.color.ink));
                        text.setLineSpacing(0, 1.35f);
                        text.setPadding(ui.dp(6), ui.dp(12), ui.dp(6), ui.dp(14));
                        text.setTextIsSelectable(true);
                        scroll = ui.scroll(text);
                    }
                    LinearLayout nav = ui.row(ui.root);
                    prev = ui.button(nav, "Prev", false, () -> move(index - 1));
                    counter = ui.button(nav, "", false, this::jump);
                    ui.stretch(counter);
                    next = ui.button(nav, "Next", true, () -> move(index + 1));
                    // A one-page book has nothing to page through, so opening it counts as
                    // reading it: display(true) immediately records 100% progress. Books with
                    // real pages never save on open; only page turns do (via move()).
                    display(doc.count == 1 && pos.optDouble("percentage", 0) < 100);
                    state.setText(R.string.local);
                    ui.run(
                            Shelf.NETWORK,
                            () -> {
                                if (!closed) shelf.sync(shelf.api(), id);
                                return shelf.position(id);
                            },
                            remote -> {
                                int target = Position.page(remote, doc.count, pdf);
                                if (revision == 0 && target != index) {
                                    index = target;
                                    display(false);
                                }
                                state.setText(R.string.saved);
                            },
                            error -> {
                                state.setText(R.string.offline);
                                if (error instanceof Api.HttpError http && http.code == 401)
                                    ui.problem(error);
                            });
                },
                error -> {
                    ui.problem(error);
                    ui.library();
                });
    }

    private void jump() {
        EditText field = new EditText(ui);
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        field.setHint("1 to " + doc.count);
        new MaterialAlertDialogBuilder(ui)
                .setTitle("Go to page")
                .setView(field)
                .setPositiveButton(
                        "Go",
                        (d, i) -> {
                            try {
                                move(Integer.parseInt(field.getText().toString()) - 1);
                            } catch (NumberFormatException ignored) {
                                ui.toast("Enter a page number.");
                            }
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void move(int target) {
        if (target < 0 || target >= doc.count || target == index) return;
        revision++;
        index = target;
        display(true);
    }

    private void display(boolean changed) {
        counter.setText(ui.getString(R.string.pages, index + 1, doc.count));
        if (pdf) {
            int target = index;
            prev.setEnabled(false);
            next.setEnabled(false);
            counter.setEnabled(false);
            ui.run(
                    Shelf.DISK,
                    () -> doc.render(target),
                    bitmap -> {
                        if (target != index) return;
                        image.setImageBitmap(bitmap);
                        ready(changed);
                    },
                    error -> {
                        ui.toast("Could not render this page.");
                        ui.library();
                    });
        } else {
            text.setText(doc.pages.get(index));
            ready(changed);
        }
    }

    private void ready(boolean changed) {
        scroll.scrollTo(0, 0);
        prev.setEnabled(index > 0);
        next.setEnabled(index + 1 < doc.count);
        counter.setEnabled(true);
        if (changed && !closed) {
            try {
                shelf.save(
                        id, Position.write(id, index, doc.count, pdf, System.currentTimeMillis()));
            } catch (JSONException e) {
                ui.problem(e);
            }
        }
    }

    void close() {
        closed = true;
        Shelf.DISK.execute(
                () -> {
                    if (doc != null) doc.close();
                });
    }
}
