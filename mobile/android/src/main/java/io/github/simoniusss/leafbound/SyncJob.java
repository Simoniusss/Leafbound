package io.github.simoniusss.leafbound;

import android.app.job.*;
import android.content.*;

public final class SyncJob extends JobService {
    private static final int ID = 319;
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
                                try {
                                    shelf.sync(api, id);
                                } catch (Api.HttpError e) {
                                    if (e.code == 401) throw e;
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

    @Override
    public boolean onStopJob(JobParameters params) {
        running = null;
        return true;
    }
}
