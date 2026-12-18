package io.github.simoniusss.leafbound;

import android.annotation.SuppressLint;
import android.net.http.SslError;
import android.view.View;
import android.webkit.*;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.util.Collections;

final class PrivateReader extends WebViewClient {
    private final LibraryServer server;
    private final Runnable failure;

    private PrivateReader(LibraryServer server, Runnable failure) {
        this.server = server;
        this.failure = failure;
    }

    @SuppressLint("SetJavaScriptEnabled") // The verified library is a Vue application. No native JS interface is exposed.
    static void install(WebView view, LibraryServer server, Runnable failure) {
        view.setSaveEnabled(false);
        view.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false);
        WebSettings settings = view.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setGeolocationEnabled(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(true);
        settings.setSafeBrowsingEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setUserAgentString(settings.getUserAgentString() + " LeafboundAndroid/1");
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptEnabled(true);
        view.setWebChromeClient(new WebChromeClient());
        view.setWebViewClient(new PrivateReader(server, failure));
        // No background sync or service-worker fetches outside this foreground reader.
        blockWorkers();
    }

    static void blockWorkers() {
        ServiceWorkerWebSettings settings = ServiceWorkerController.getInstance().getServiceWorkerWebSettings();
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccess(false);
        settings.setBlockNetworkLoads(true);
    }

    @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        String url = request.getUrl().toString();
        if (server.allows(url) || !request.isForMainFrame() && url.startsWith("data:")) return null;
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        if (server.allows(request.getUrl().toString())) return false;
        if (!request.isForMainFrame() && "blob".equals(request.getUrl().getScheme())) return false;
        if (request.isForMainFrame()) Toast.makeText(view.getContext(), R.string.blocked, Toast.LENGTH_SHORT).show();
        return true;
    }

    @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
        if (!server.allows(url)) {
            view.stopLoading();
            view.post(failure);
        }
    }

    @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
        handler.cancel();
    }

    @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request.isForMainFrame()) view.post(failure);
    }

    @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
        failure.run();
        return true;
    }
}
