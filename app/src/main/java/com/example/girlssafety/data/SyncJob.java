package com.example.girlssafety.data;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Finishes a failed upload once there is internet again, even if the app was closed or the phone restarted. */
public class SyncJob extends JobService {
    private static final int ID = 1;

    static void schedule(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (jobs == null || jobs.getPendingJob(ID) != null) return;
        jobs.schedule(new JobInfo.Builder(ID, new ComponentName(context, SyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setBackoffCriteria(30_000, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                .setPersisted(true).build());
    }

    static void cancel(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (jobs != null) jobs.cancel(ID);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        if (!AccountSync.isSignedIn()) return false;
        AccountSync.sync(this, ok -> LiveShare.flush(this, ended -> jobFinished(params, !ok || !ended)));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
