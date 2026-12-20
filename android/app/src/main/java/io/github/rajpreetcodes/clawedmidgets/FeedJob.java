package io.github.rajpreetcodes.clawedmidgets;

import android.app.job.*;
import android.content.*;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.*;

public class FeedJob extends JobService {
    private static final int JOB = 14;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> pending;

    static void schedule(Context c) {
        Store store = new Store(c);
        for (String id : store.ids()) {
            if (store.read("url."+id).isEmpty()) continue;
            JobScheduler scheduler = c.getSystemService(JobScheduler.class);
            if (scheduler.getPendingJob(JOB)==null)
                scheduler.schedule(new JobInfo.Builder(JOB,new ComponentName(c,FeedJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
            return;
        }
    }

    @Override public boolean onStartJob(JobParameters params) {
        Store store = new Store(this);
        Handler ui = new Handler(Looper.getMainLooper());
        pending = worker.submit(() -> {
            for (String id : store.ids()) {
                if (Thread.currentThread().isInterrupted()) return;
                String grant = store.read("grant."+id);
                String url = store.read("url."+id);
                if (url.isEmpty() || grant.isEmpty() || !grant.equals(store.read("grant."+id))) continue;
                String data;
                try { data = Provider.feed(url); }
                catch (Exception e) { data = ""; }
                String result = data;
                ui.post(() -> {
                    if (!store.read("grant."+id).equals(grant)) return;
                    SharedPreferences.Editor edit = store.prefs.edit();
                    if (result.isEmpty()) edit.putString("error."+id,"failed");
                    else edit.putString("snapshot."+id,result).remove("error."+id);
                    edit.apply();
                    HomeWidget.refresh(this);
                });
            }
            if (!Thread.currentThread().isInterrupted()) ui.post(() -> jobFinished(params,false));
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (pending!=null) pending.cancel(true);
        return true;
    }

    @Override public void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
