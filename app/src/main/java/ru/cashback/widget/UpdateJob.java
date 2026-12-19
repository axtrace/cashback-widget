package ru.cashback.widget;

import android.app.job.*;
import android.content.*;
import android.net.*;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Фоновое задание никогда не вызывает установщик. */
public final class UpdateJob extends JobService {
    static final int ID=140052;
    private Future<?> running;

    static void ensure(Context c) {
        SharedPreferences p=UpdateStore.prefs(c);
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        if (scheduler==null) return;
        try {
            JobInfo previous=scheduler.getPendingJob(ID);
            if (!p.getBoolean(UpdateStore.CHECK,true)) {
                if (previous!=null) scheduler.cancel(ID);
                return;
            }
            int type=p.getBoolean(UpdateStore.WIFI,false)?JobInfo.NETWORK_TYPE_UNMETERED:JobInfo.NETWORK_TYPE_ANY;
            if (previous!=null && previous.getNetworkType()==type) return;
            JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,UpdateJob.class))
                    .setPeriodic(TimeUnit.DAYS.toMillis(1)).setRequiredNetworkType(type).setPersisted(true).build();
            if (scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS) return;
        } catch (RuntimeException ignored) { /* На устройстве могут быть запрещены фоновые задачи. */ }
        p.edit().putString(UpdateStore.STATUS,"Android ограничил фоновые проверки. Проверьте вручную.").apply();
    }

    @Override public boolean onStartJob(JobParameters params) {
        SharedPreferences p=UpdateStore.prefs(this);
        if (!p.getBoolean(UpdateStore.CHECK,true)) return false;
        running=UpdateStore.WORKER.submit(()->{
            try {
                ConnectivityManager cm=getSystemService(ConnectivityManager.class);
                Network net=cm==null?null:cm.getActiveNetwork();
                if (net==null || !p.getBoolean(UpdateStore.CHECK,true)) return;
                NetworkCapabilities caps=cm.getNetworkCapabilities(net);
                // Фиксируем сеть для всех запросов, в том числе после редиректа CDN.
                boolean download=p.getBoolean(UpdateStore.WIFI,false) && caps!=null
                        && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                        && !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
                UpdateStore.refresh(this,new UpdateSource(net::openConnection),download,null);
            } catch (Exception ex) {
                if (!Thread.currentThread().isInterrupted()) UpdateStore.failure(this,ex);
            } finally {
                new Handler(Looper.getMainLooper()).post(()->{
                    if (active==params) {
                        active=null;
                        running=null;
                        jobFinished(params,false);
                    }
                });
            }
        });
        active=params;
        return true;
    }

    private JobParameters active;

    @Override public boolean onStopJob(JobParameters params) {
        active=null;
        if (running!=null) running.cancel(true);
        running=null;
        return false;
    }
}
