package io.github.simoniusss.leafbound;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import javax.net.ssl.HttpsURLConnection;

/** A single HTTPS origin. Never derive allowed hosts from a redirect or from page content. */
final class LibraryServer {
    final String origin;

    LibraryServer(String address) {
        URI uri = URI.create(address.trim());
        if (uri.isOpaque() || !uri.getRawPath().isEmpty() && !"/".equals(uri.getRawPath())
                || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException();
        }
        origin = originOf(uri);
    }

    private static String originOf(URI uri) {
        String host = uri.getHost();
        int port = uri.getPort();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                || port == 0 || port > 65535 || host.contains("%") || host.endsWith(".")
                || uri.getRawAuthority().endsWith(":")) {
            throw new IllegalArgumentException();
        }
        // Reject non-canonical IPv4 addresses that Chromium may interpret differently from Java.
        if (host.matches("(?i)(.*\\.)?(0x[0-9a-f]*|[0-9]+)")) {
            String[] parts = host.split("\\.");
            if (parts.length != 4) throw new IllegalArgumentException();
            for (String part : parts) {
                if (!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part) > 255) {
                    throw new IllegalArgumentException();
                }
            }
        }
        return "https://" + host.toLowerCase(Locale.ROOT) + (port == -1 || port == 443 ? "" : ":" + port);
    }

    boolean allows(String url) {
        try {
            return origin.equals(originOf(URI.create(url)));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    String verify() throws IOException {
        HttpsURLConnection request = (HttpsURLConnection) URI.create(origin + "/api/v1/server-identity")
                .toURL().openConnection();
        request.setInstanceFollowRedirects(false);
        request.setUseCaches(false);
        request.setConnectTimeout(8000);
        request.setReadTimeout(8000);
        request.setRequestProperty("Accept", "application/json");
        try {
            if (request.getResponseCode() != 200) throw new IOException();
            try (InputStream stream = request.getInputStream()) {
                return readIdentity(stream);
            }
        } finally {
            request.disconnect();
        }
    }

    static String readIdentity(InputStream stream) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int count;
        while ((count = stream.read(buffer)) != -1) {
            if (body.size() + count > 4096) throw new IOException();
            body.write(buffer, 0, count);
        }
        try {
            JSONObject data = new JSONObject(new String(body.toByteArray(), StandardCharsets.UTF_8));
            // Leafbound preserves the upstream wire protocol for server compatibility.
            if (!"bookorbit".equals(data.get("product")) || !Integer.valueOf(1).equals(data.get("protocolVersion"))) {
                throw new IOException();
            }
            String id = data.getString("instanceId");
            if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) throw new IOException();
            return id;
        } catch (JSONException | IllegalArgumentException ex) {
            throw new IOException("Invalid library identity");
        }
    }
}
