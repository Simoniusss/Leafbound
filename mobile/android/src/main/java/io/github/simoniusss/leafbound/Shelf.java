package io.github.simoniusss.leafbound;

import android.content.*;

import org.json.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class Shelf {
    static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    static final ExecutorService DISK = Executors.newSingleThreadExecutor();
    private static final Object LOCK = new Object();
    final Context app;
    final SharedPreferences prefs;
    private final File dir;

    Shelf(Context context) {
        app = context.getApplicationContext();
        prefs = app.getSharedPreferences("native", Context.MODE_PRIVATE);
        dir = new File(app.getNoBackupFilesDir(), "books");
    }

    File file(int id) {
        return new File(dir, Integer.toString(id));
    }

    boolean connected() {
        return prefs.contains("session");
    }

    String origin() {
        return prefs.getString("origin", "");
    }

    String owner() {
        return prefs.getString("owner", "");
    }

    void signIn(String url, String user, String password) throws Exception {
        LibraryServer server = new LibraryServer(url);
        String instance = server.verify();
        String prefix = server.origin + "/" + instance + "/";
        if (connected() && !owner().startsWith(prefix)) throw new SecurityException();
        Api api = new Api(server, null, null);
        JSONObject data = api.login(user, password);
        String account = prefix + data.getJSONObject("user").getInt("id");
        if (connected() && !owner().equals(account)) {
            new Api(server, data, null).logout();
            throw new SecurityException();
        }
        if (!prefs.edit()
                .putString("origin", server.origin)
                .putString("owner", account)
                .putString("session", Vault.seal(data, account))
                .remove("expired")
                .commit()) throw new IOException();
        SyncJob.schedule(app);
    }

    Api api() throws Exception {
        LibraryServer server = new LibraryServer(origin());
        String account = owner();
        if (!account.startsWith(server.origin + "/" + server.verify() + "/"))
            throw new SecurityException();
        return new Api(
                server,
                Vault.open(prefs.getString("session", ""), account),
                data -> {
                    if (!prefs.edit().putString("session", Vault.seal(data, account)).commit())
                        throw new IOException();
                });
    }

    boolean forget() throws IOException {
        boolean revoked = false;
        try {
            api().logout();
            revoked = true;
        } catch (Exception ignored) {
        }
        synchronized (LOCK) {
            SyncJob.cancel(app);
            File[] files = dir.listFiles();
            if (files != null) for (File f : files) if (!f.delete()) throw new IOException();
            if (!prefs.edit().clear().commit()) throw new IOException();
            try {
                Vault.clear();
            } catch (Exception ignored) {
            }
        }
        return revoked;
    }

    void download(JSONObject book) throws Exception {
        int id = book.getInt("id");
        if (prefs.contains("book" + id)) return;
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
        File temp = new File(dir, "partial");
        try {
            Api api = api();
            api.download(id, temp);
            Document.validate(temp, book.getBoolean("pdf"));
            JSONObject position = api.progress(id, null);
            if (position.getInt("fileId") != id || !temp.renameTo(file(id)))
                throw new IOException();
            if (!prefs.edit()
                    .putString("book" + id, book.toString())
                    .putString("pos" + id, position.toString())
                    .commit()) throw new IOException();
        } finally {
            if (temp.exists()) temp.delete();
        }
    }

    void remove(int id) throws IOException {
        synchronized (LOCK) {
            if (prefs.contains("dirty" + id) || !file(id).delete()) throw new IOException();
            prefs.edit().remove("book" + id).remove("pos" + id).remove("recent" + id).remove("fail" + id).apply();
        }
    }

    JSONObject position(int id) throws JSONException {
        return new JSONObject(prefs.getString("pos" + id, "{}"));
    }

    void save(int id, JSONObject write) {
        synchronized (LOCK) {
            if (!prefs.contains("book" + id)) return;
            prefs.edit()
                    .putString("pos" + id, write.toString())
                    .putString("dirty" + id, write.toString())
                    .putLong("recent" + id, System.currentTimeMillis())
                    .apply();
            SyncJob.schedule(app);
        }
    }

    // Only acknowledge the exact edit sent. A page turn during a request remains queued.
    void sync(Api api, int id) throws Exception {
        String snapshot = prefs.getString("dirty" + id, null);
        JSONObject stored = api.progress(id, snapshot == null ? null : new JSONObject(snapshot));
        acknowledge(id, snapshot, stored);
    }

    void acknowledge(int id, String snapshot, JSONObject stored) throws Exception {
        if (stored.getInt("fileId") != id || !stored.has("percentage")) throw new IOException();
        synchronized (LOCK) {
            if (prefs.contains("book" + id)
                    && Objects.equals(snapshot, prefs.getString("dirty" + id, null))) {
                prefs.edit().putString("pos" + id, stored.toString()).remove("dirty" + id).apply();
            }
        }
    }

    List<Integer> ids(String prefix) {
        List<Integer> list = new ArrayList<>();
        for (String key : prefs.getAll().keySet())
            if (key.startsWith(prefix)) list.add(Integer.parseInt(key.substring(prefix.length())));
        list.sort(Comparator.comparingLong(id -> -prefs.getLong("recent" + id, 0)));
        return list;
    }
}
