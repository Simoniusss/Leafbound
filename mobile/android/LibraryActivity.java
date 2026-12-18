package io.github.simoniusss.leafbound;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import java.net.URI;

public final class LibraryActivity extends Activity {
    private static final int GREEN = 0xff174c3e;
    private static final int PAPER = 0xfffff8e9;
    private WebView reader;
    private LinearLayout shell;
    private EditText address;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(PAPER);
        shell.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        setContentView(shell);
        home();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private Button action(String title, View.OnClickListener click) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(title);
        button.setTextColor(GREEN);
        button.setBackgroundColor(PAPER);
        button.setOnClickListener(click);
        return button;
    }

    private void home() {
        shell.removeAllViews();
        if (reader != null) {
            reader.destroy();
            reader = null;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        shell.addView(scroll);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setGravity(Gravity.CENTER);
        form.setPadding(dp(28), dp(24), dp(28), dp(24));
        scroll.addView(form);
        ImageView mark = new ImageView(this);
        mark.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        form.addView(mark, dp(80), dp(80));
        TextView title = new TextView(this);
        title.setText("Leafbound");
        title.setTextSize(36);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.SERIF);
        title.setTextColor(GREEN);
        form.addView(title);
        TextView label = new TextView(this);
        label.setText("Enter your trusted library’s HTTPS address.");
        label.setPadding(0, dp(32), 0, dp(8));
        form.addView(label);
        address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setSingleLine();
        address.setHint("https://books.example.org");
        address.setText(getPreferences(0).getString("server", ""));
        form.addView(address);
        Button open = action("Open library", v -> connect("/"));
        open.setBackgroundColor(GREEN);
        open.setTextColor(PAPER);
        form.addView(open);
        form.addView(action("My collections", v -> connect("/collections")));
        form.addView(action("Legal notices and source", v -> notices()));
    }

    private void notices() {
        TextView text = new TextView(this);
        text.setPadding(dp(20),dp(16),dp(20),dp(16));
        text.setAutoLinkMask(Linkify.WEB_URLS);
        text.setText("This is a modified version of BookOrbit and is not an official BookOrbit release. 18 December 2026\n\n"
            + "Source code\nhttps://github.com/Simoniusss/Leafbound/tree/leafbound-0.1.0\n\n"
            + "Powered by BookOrbit\nOriginal project https://github.com/bookorbit/bookorbit\n"
            + "Copyright (C) 2025-2026 neon. Additional copyright is held by the respective BookOrbit contributors.\n\n"
            + "Licensed under the GNU Affero General Public License, version 3 only, with additional terms. This software is provided without warranty. You may redistribute and modify it under those terms.");
        Linkify.addLinks(text, java.util.regex.Pattern.compile("Powered by BookOrbit"), "",
            null, (match, url) -> "https://github.com/bookorbit/bookorbit");
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        new AlertDialog.Builder(this).setTitle("About Leafbound").setView(scroll).setPositiveButton("Close",null).show();
    }

    private void connect(String path) {
        String input = address.getText().toString().trim();
        if (!input.matches("https://[a-zA-Z0-9.-]+(:[0-9]{1,5})?/?")) {
            address.setError("Use an HTTPS address without a path");
            return;
        }
        String origin = input.replaceFirst("/$", "");
        URI server = URI.create(origin);
        if (server.getHost() == null || server.getPort() > 65535 || server.getPort() == 0) {
            address.setError("Check the server name and port");
            return;
        }
        getPreferences(0).edit().putString("server", origin).apply();
        shell.removeAllViews();
        shell.addView(action("‹  " + server.getAuthority(), v -> home()));
        reader = new WebView(this);
        shell.addView(reader, new LinearLayout.LayoutParams(-1, 0, 1));
        WebSettings settings = reader.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        reader.setWebChromeClient(new WebChromeClient());
        reader.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                Uri url = request.getUrl();
                if (!"https".equals(url.getScheme())) return true;
                if (server.getAuthority().equalsIgnoreCase(url.getAuthority())) return false;
                if (request.hasGesture()) {
                    Intent intent = new Intent(Intent.ACTION_VIEW, url);
                    if (intent.resolveActivity(getPackageManager()) != null) startActivity(intent);
                }
                return true;
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame() && view == reader && !isFinishing()) {
                    new AlertDialog.Builder(LibraryActivity.this).setTitle("Library unavailable")
                        .setMessage("Check the address, certificate and network connection.")
                        .setPositiveButton("Retry", (dialog, id) -> view.reload())
                        .setNegativeButton("Change server", (dialog, id) -> home()).show();
                }
            }
        });
        reader.loadUrl(origin + path);
    }

    @Override public void onBackPressed() {
        if (reader == null) super.onBackPressed();
        else if (reader.canGoBack()) reader.goBack();
        else home();
    }

    @Override protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override protected void onDestroy() {
        shell.removeAllViews();
        if (reader != null) reader.destroy();
        super.onDestroy();
    }
}
