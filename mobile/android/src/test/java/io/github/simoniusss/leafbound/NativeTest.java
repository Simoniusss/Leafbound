package io.github.simoniusss.leafbound;

import static org.junit.Assert.*;

import android.app.job.*;
import android.content.Context;
import android.view.*;
import android.widget.*;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class NativeTest {
    private static TextView find(View v, String text) {
        if (v instanceof TextView t && t.getText().toString().equals(text)) return t;
        if (v instanceof ViewGroup g)
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView found = find(g.getChildAt(i), text);
                if (found != null) return found;
            }
        return null;
    }

    @Test
    public void secureLoginAndObtainium() {
        try (var controller = Robolectric.buildActivity(LibraryActivity.class).setup()) {
            LibraryActivity activity = controller.get();
            assertTrue(
                    (activity.getWindow().getAttributes().flags
                                    & WindowManager.LayoutParams.FLAG_SECURE)
                            != 0);
            assertNotNull(find(activity.root, "Sign in"));
            find(activity.root, "Add to Obtainium").performClick();
            var link = Shadows.shadowOf(activity).getNextStartedActivity().getData();
            assertEquals("obtainium", link.getScheme());
            assertEquals("add", link.getHost());
            assertEquals("/" + LibraryActivity.FEED, link.getPath());
        }
    }

    @Test
    public void offlineShelfSurvivesRestartAndQueuesNetworkJob() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        Shelf store = new Shelf(app);
        JSONObject book = new JSONObject().put("id", 9).put("title", "Orchard").put("pdf", false);
        store.prefs
                .edit()
                .putString("session", "offline")
                .putString("book9", book.toString())
                .commit();
        assertTrue(store.file(9).getParentFile().mkdirs());
        ReadingTest.fixture(store.file(9), "<html><body>First chapter</body></html>");
        try (var controller = Robolectric.buildActivity(LibraryActivity.class).setup()) {
            LibraryActivity activity = controller.get();
            assertNotNull(find(activity.root, "Orchard"));
            find(activity.root, "Read").performClick();
            Shelf.DISK.submit(() -> {}).get();
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertNotNull(find(activity.root, "First chapter"));
            find(activity.root, "Next").performClick();
            assertNotNull(find(activity.root, "Last chapter"));
            Shelf reopened = new Shelf(app);
            assertEquals(100, reopened.position(9).getDouble("percentage"), 0);
            assertEquals(java.util.Collections.singletonList(9), reopened.ids("dirty"));
            JobInfo job = app.getSystemService(JobScheduler.class).getAllPendingJobs().get(0);
            assertEquals(JobInfo.NETWORK_TYPE_ANY, job.getNetworkType());
            assertTrue(job.isPersisted());
            find(activity.root, "Back").performClick();
            find(activity.root, "Library").performClick();
            assertNotNull(find(activity.root, "Search"));
        }
    }

    @Test
    public void delayedResponseCannotEraseNewerEdit() throws Exception {
        Shelf shelf = new Shelf(RuntimeEnvironment.getApplication());
        shelf.prefs.edit().putString("book7", "{}").commit();
        JSONObject first = Position.write(7, 1, 3, false, 1000);
        JSONObject second = Position.write(7, 2, 3, false, 2000);
        shelf.save(7, first);
        String snapshot = shelf.prefs.getString("dirty7", null);
        shelf.save(7, second);
        shelf.acknowledge(7, snapshot, first);
        assertEquals(100, shelf.position(7).getDouble("percentage"), 0);
        assertTrue(shelf.prefs.contains("dirty7"));
        shelf.acknowledge(7, second.toString(), second);
        assertFalse(shelf.prefs.contains("dirty7"));
    }
}
