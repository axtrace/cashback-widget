package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.net.URL;
import java.text.DateFormat;
import java.util.Date;

public final class UpdateActivity extends Activity {
    private SharedPreferences prefs;
    private Button action,check;
    private TextView status,time;
    private Switch auto,wifi;
    private boolean busy;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->render();

    static String label(Context context) {
        String version=UpdateStore.available(context);
        return version.isEmpty()?context.getString(R.string.update_title)
                :context.getString(UpdateStore.ready(context)?R.string.update_install:R.string.update_available,version);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.updates);
        prefs=UpdateStore.prefs(this);
        TextView current=findViewById(R.id.update_current);
        current.setText(getString(R.string.update_current,UpdateStore.installed(this)));
        status=findViewById(R.id.update_status);
        time=findViewById(R.id.update_time);
        action=findViewById(R.id.update_action);
        check=findViewById(R.id.update_check);
        auto=findViewById(R.id.update_auto);
        wifi=findViewById(R.id.update_wifi);
        auto.setChecked(prefs.getBoolean(UpdateStore.CHECK,true));
        wifi.setChecked(auto.isChecked() && prefs.getBoolean(UpdateStore.WIFI,false));
        auto.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean(UpdateStore.CHECK,on).apply();
            if (!on) wifi.setChecked(false);
            UpdateJob.ensure(this);
        });
        wifi.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean(UpdateStore.WIFI,on).apply();
            UpdateJob.ensure(this);
        });
        check.setOnClickListener(v->refresh(null));
        findViewById(R.id.update_back).setOnClickListener(v->finish());
    }

    @Override protected void onStart() {
        super.onStart();
        prefs.registerOnSharedPreferenceChangeListener(listener);
        render();
    }

    @Override protected void onStop() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        super.onStop();
    }

    private void render() {
        if (busy) return;
        wifi.setEnabled(auto.isChecked());
        String version=UpdateStore.available(this);
        long date=prefs.getLong(UpdateStore.DATE,0);
        String error=prefs.getString(UpdateStore.STATUS,"");
        boolean ready=UpdateStore.ready(this);
        if (!error.isEmpty()) status.setText(error);
        else if (version.isEmpty()) status.setText(date==0?R.string.update_initial:R.string.update_no);
        else status.setText(getString(ready?R.string.update_ready:R.string.update_available,version));
        time.setVisibility(date==0?View.GONE:View.VISIBLE);
        if (date!=0) time.setText(getString(R.string.update_time,
                DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(date))));
        action.setEnabled(true);
        check.setEnabled(true);
        action.setVisibility(version.isEmpty()?View.GONE:View.VISIBLE);
        if (version.isEmpty()) return;
        action.setText(ready?getString(R.string.update_install,version):getString(
                R.string.update_download,version,prefs.getInt(UpdateStore.SIZE,0)/1048576d));
        action.setOnClickListener(v->{
            if (ready) install(version,prefs.getString(UpdateStore.HASH,""));
            else refresh(version);
        });
    }

    private void waitFor(int message) {
        busy=true;
        status.setText(message);
        action.setEnabled(false);
        check.setEnabled(false);
    }

    private void refresh(String requested) {
        waitFor(requested==null?R.string.update_wait:R.string.update_loading);
        Context c=getApplicationContext();
        UpdateStore.WORKER.execute(()->{
            try { UpdateStore.refresh(c,new UpdateSource(URL::openConnection),requested!=null,requested); }
            catch (Exception ex) { UpdateStore.failure(c,ex); }
            runOnUiThread(()->{
                busy=false;
                if (!isDestroyed()) render();
            });
        });
    }

    private void install(String version,String hash) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this).setTitle(R.string.update_allow).setMessage(R.string.update_permission)
                    .setPositiveButton(R.string.update_settings,(dialog,which)->launch(new Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()))))
                    .setNegativeButton(android.R.string.cancel,null).show();
            return;
        }
        waitFor(R.string.update_verifying);
        Context c=getApplicationContext();
        UpdateStore.WORKER.execute(()->{
            boolean verified;
            try {
                UpdateStore.verify(c,UpdateStore.file(c,hash),version,hash);
                verified=true;
            } catch (Exception ex) {
                verified=false;
                if (hash.equals(prefs.getString(UpdateStore.HASH,""))) {
                    prefs.edit().remove(UpdateStore.READY).remove(UpdateStore.HASH)
                            .putString(UpdateStore.STATUS,getString(R.string.update_bad_apk)).apply();
                    if (!hash.isEmpty()) UpdateStore.file(c,hash).delete();
                }
            }
            boolean valid=verified;
            runOnUiThread(()->{
                busy=false;
                if (isDestroyed() || isFinishing()) return;
                render();
                if (valid && hasWindowFocus() && hash.equals(prefs.getString(UpdateStore.HASH,"")))
                    launch(installIntent(c,hash));
            });
        });
    }

    static Intent installIntent(Context c,String hash) {
        return new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateProvider.uri(c,hash),UpdateProvider.APK)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    private void launch(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this,R.string.update_cannot,Toast.LENGTH_LONG).show();
        }
    }
}
