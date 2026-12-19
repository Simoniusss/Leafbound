package io.github.simoniusss.leafbound;

import android.app.job.*;
import android.content.*;

public final class SyncJob extends JobService {
    private static final int ID = 319;
    /** A file that keeps failing stops automatic retries here; "Sync progress" in the menu still retries it. */
    private static final int MAX_ATTEMPTS = 10;
    private static final String TAG = "LeafboundSync";
    private volatile JobParameters running;

    static void schedule(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (jobs.getPendingJob(ID) == null)
            jobs.schedule(
                    new JobInfo.Builder(ID, new ComponentName(context, SyncJob.class))
                            .setPersisted(true)
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setMinimumLatency(3000)
                            .setBackoffCriteria(30000, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                            .build());
    }

    static void cancel(Context context) {
        context.getSystemService(JobScheduler.class).cancel(ID);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        running = params;
        Shelf shelf = new Shelf(this);
        Shelf.NETWORK.execute(
                () -> {
                    if (running != params) return;
                    try {
                        if (!shelf.ids("dirty").isEmpty()) {
                            Api api = shelf.api();
                            for (int id : shelf.ids("dirty")) {
                                if (running != params) return;
                                if (shelf.prefs.getInt("fail" + id, 0) >= MAX_ATTEMPTS) continue;
                                try {
                                    shelf.sync(api, id);
                                    // Only a fully acknowledged sync clears the failure counter.
                                    if (!shelf.prefs.contains("dirty" + id))
                                        shelf.prefs.edit().remove("fail" + id).apply();
                                } catch (Api.HttpError e) {
                                    if (e.code == 401) throw e;
                                    failed(shelf, id, "HTTP " + e.code);
                                } catch (Exception e) {
                                    failed(shelf, id, e.getClass().getSimpleName());
                                }
                            }
                        }
                    } catch (Api.HttpError e) {
                        if (e.code == 401) shelf.prefs.edit().putBoolean("expired", true).apply();
                    } catch (Exception ignored) {
                        /* Network errors leave the durable queue intact. */
                    }
                    postCompletion(
                            () -> {
                                if (running != params) return;
                                running = null;
                                jobFinished(
                                        params,
                                        !shelf.prefs.getBoolean("expired", false)
                                                && !shelf.ids("dirty").isEmpty());
                            });
                });
        return true;
    }

    private void postCompletion(Runnable task) {
        new android.os.Handler(getMainLooper()).post(task);
    }

    private static void failed(Shelf shelf, int id, String cause) {
        int attempts = shelf.prefs.getInt("fail" + id, 0) + 1;
        shelf.prefs.edit().putInt("fail" + id, attempts).apply();
        android.util.Log.w(TAG, "Progress sync for file " + id + " failed (" + cause + ", attempt " + attempts + ")");
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        running = null;
        return true;
    }
}
