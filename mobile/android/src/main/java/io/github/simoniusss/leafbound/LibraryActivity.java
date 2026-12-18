package io.github.simoniusss.leafbound;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebStorageCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LibraryActivity extends AppCompatActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private WebView reader;
    private SharedPreferences saved;
    private TextInputLayout field;
    private TextInputEditText address;
    private MaterialCheckBox remember;
    private MaterialButton connect;
    private FrameLayout root;
    private boolean busy;
    private long backgroundSince;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        WebView.setWebContentsDebuggingEnabled(false);
        saved = getPreferences(MODE_PRIVATE);
        root = new FrameLayout(this);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            var bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (reader == null) finish();
                else if (reader.canGoBack()) reader.goBack();
                else confirmDisconnect();
            }
        });
        showLauncher(0);
    }

    private void showLauncher(int error) {
        root.removeAllViews();
        getLayoutInflater().inflate(R.layout.connect, root);
        field = findViewById(R.id.field);
        address = findViewById(R.id.address);
        remember = findViewById(R.id.remember);
        connect = findViewById(R.id.connect);
        address.setText(saved.getString("origin", ""));
        remember.setChecked(saved.contains("origin"));
        remember.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) saved.edit().clear().apply();
        });
        connect.setOnClickListener(v -> verify());
        address.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            verify();
            return true;
        });
        findViewById(R.id.legal).setOnClickListener(v -> notices());
        setBusy(true, R.string.clearing);
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) {
            WebStorageCompat.deleteBrowsingData(WebStorage.getInstance(), () -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false, R.string.connect);
                if (error != 0) field.setError(getString(error));
            });
        } else {
            field.setError(getString(R.string.update));
            connect.setText(R.string.connect);
            findViewById(R.id.progress).setVisibility(View.INVISIBLE);
        }
    }

    private void setBusy(boolean loading, int label) {
        busy = loading;
        connect.setText(label);
        connect.setEnabled(!loading);
        address.setEnabled(!loading);
        remember.setEnabled(!loading);
        findViewById(R.id.progress).setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
    }

    private void verify() {
        if (busy) return;
        field.setError(null);
        LibraryServer server;
        try {
            server = new LibraryServer(String.valueOf(address.getText()));
        } catch (IllegalArgumentException ex) {
            field.setError(getString(R.string.invalid));
            return;
        }
        setBusy(true, R.string.connecting);
        worker.execute(() -> {
            try {
                String identity = server.verify();
                runOnUiThread(() -> open(server, identity));
            } catch (IOException | IllegalArgumentException ex) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusy(false, R.string.connect);
                    field.setError(getString(R.string.unavailable));
                });
            }
        });
    }

    private void open(LibraryServer server, String identity) {
        if (isFinishing() || isDestroyed()) return;
        if (server.origin.equals(saved.getString("origin", "")) && !identity.equals(saved.getString("id", ""))) {
            setBusy(false, R.string.connect);
            field.setError(getString(R.string.changed));
            return;
        }
        if (remember.isChecked()) {
            saved.edit().putString("origin", server.origin).putString("id", identity).apply();
        }
        address.setText("");
        root.removeAllViews();
        getLayoutInflater().inflate(R.layout.reader, root);
        ((TextView) findViewById(R.id.server)).setText(server.origin);
        findViewById(R.id.disconnect).setOnClickListener(v -> confirmDisconnect());
        reader = new WebView(this);
        PrivateReader.install(reader, server, () -> disconnect(R.string.unavailable));
        ((FrameLayout) findViewById(R.id.content)).addView(reader);
        reader.loadUrl(server.origin + "/");
    }

    private void confirmDisconnect() {
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.leave).setMessage(R.string.leave_body)
            .setNegativeButton(R.string.stay, null)
            .setPositiveButton(R.string.disconnect, (dialog, id) -> disconnect(0)).show();
    }

    private void disconnect(int error) {
        if (reader == null || isDestroyed() || isFinishing()) return;
        destroyReader();
        showLauncher(error);
    }

    private void destroyReader() {
        if (reader == null) return;
        WebView previous = reader;
        reader = null;
        ((FrameLayout) findViewById(R.id.content)).removeView(previous);
        previous.destroy();
        PrivateReader.blockWorkers();
    }

    private void browse(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException ex) {
            new MaterialAlertDialogBuilder(this).setMessage(url).setPositiveButton(android.R.string.ok, null).show();
        }
    }

    private void notices() {
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.legal)
            .setMessage(getString(R.string.privacy) + "\n\n" + getString(R.string.license)
                    + "\n\nOriginal project https://github.com/bookorbit/bookorbit")
            .setNeutralButton(R.string.powered, (d, i) -> browse("https://github.com/bookorbit/bookorbit"))
            .setPositiveButton(R.string.source, (d, i) -> browse("https://github.com/Simoniusss/Leafbound/tree/leafbound-0.2.0"))
            .setNegativeButton(android.R.string.ok, null).show();
    }

    @Override protected void onStop() {
        backgroundSince = SystemClock.elapsedRealtime();
        if (reader != null) reader.onPause();
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        if (reader != null) {
            if (backgroundSince != 0 && SystemClock.elapsedRealtime() - backgroundSince >= 300_000L) {
                disconnect(R.string.expired);
            } else {
                reader.onResume();
            }
        }
        backgroundSince = 0;
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        if (reader != null) {
            destroyReader();
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) {
                WebStorageCompat.deleteBrowsingData(WebStorage.getInstance(), () -> {});
            }
        }
        super.onDestroy();
    }
}
