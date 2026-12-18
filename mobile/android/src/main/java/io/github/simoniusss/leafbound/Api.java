package io.github.simoniusss.leafbound;

import org.json.*;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import javax.net.ssl.HttpsURLConnection;

/** One instance per operation. Calls run on the shared serial executor to avoid refresh races. */
final class Api {
    interface Save {
        void store(JSONObject credentials) throws Exception;
    }

    static final class HttpError extends IOException {
        final int code;

        HttpError(int code) {
            this.code = code;
        }
    }

    private final LibraryServer server;
    private JSONObject credentials;
    private final Save save;

    Api(LibraryServer server, JSONObject credentials, Save save) {
        this.server = server;
        this.credentials = credentials;
        this.save = save;
    }

    JSONObject login(String user, String password) throws Exception {
        return request(
                "POST",
                "auth/login",
                new JSONObject()
                        .put("username", user)
                        .put("password", password)
                        .put("clientKind", "native")
                        .put("deviceLabel", "Leafbound Android"),
                null);
    }

    void logout() throws Exception {
        request("POST", "auth/logout", refreshBody(), null);
    }

    private JSONObject refreshBody() throws JSONException {
        return new JSONObject().put("refreshToken", credentials.getString("refreshToken"));
    }

    JSONObject books(String query, int page) throws Exception {
        JSONObject data =
                new JSONObject()
                        .put("pagination", new JSONObject().put("page", page).put("size", 20))
                        .put(
                                "sort",
                                new JSONArray()
                                        .put(
                                                new JSONObject()
                                                        .put("field", "title")
                                                        .put("dir", "asc")));
        if (!query.isEmpty()) data.put("q", query);
        return call("POST", "books/query", data, null);
    }

    void download(int id, File file) throws Exception {
        call("GET", "books/files/" + id + "/download", null, file);
    }

    JSONObject progress(int id, JSONObject write) throws Exception {
        if (write == null)
            return call("GET", "reading-progress?fileId=" + id, null, null)
                    .getJSONArray("items")
                    .getJSONObject(0);
        JSONObject result =
                call(
                                "PUT",
                                "reading-progress",
                                new JSONObject().put("writes", new JSONArray().put(write)),
                                null)
                        .getJSONArray("results")
                        .getJSONObject(0);
        String status = result.getString("status");
        if (!status.equals("saved") && !status.equals("superseded")) throw new IOException();
        return result.getJSONObject("progress");
    }

    private JSONObject call(String method, String path, JSONObject body, File file)
            throws Exception {
        try {
            return request(method, path, body, file);
        } catch (HttpError error) {
            if (error.code != 401) throw error;
            credentials = request("POST", "auth/refresh", refreshBody(), null);
            save.store(credentials);
            return request(method, path, body, file);
        }
    }

    private JSONObject request(String method, String path, JSONObject body, File file)
            throws Exception {
        HttpsURLConnection c =
                (HttpsURLConnection)
                        URI.create(server.origin + "/api/v1/" + path).toURL().openConnection();
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setRequestMethod(method);
        if (!path.startsWith("auth/"))
            c.setRequestProperty("Authorization", "Bearer " + credentials.getString("accessToken"));
        try {
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(bytes);
                }
            }
            int code = c.getResponseCode();
            if (code != 200 && code != 201) throw new HttpError(code);
            try (InputStream in = c.getInputStream()) {
                if (file != null) {
                    try (OutputStream out = new FileOutputStream(file)) {
                        copy(in, out, 256 << 20);
                    }
                    return null;
                }
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                copy(in, buf, 4 << 20);
                return new JSONObject(buf.toString("UTF-8"));
            }
        } finally {
            c.disconnect();
        }
    }

    static void copy(InputStream in, OutputStream out, int limit) throws IOException {
        byte[] buffer = new byte[16384];
        for (int n; (n = in.read(buffer)) != -1; ) {
            if ((limit -= n) < 0) throw new IOException("Size limit exceeded");
            out.write(buffer, 0, n);
        }
    }
}
