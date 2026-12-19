package ru.cashback.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Один поток для проверок, загрузок и подготовки установщика. APK хранится в закрытом кеше. */
final class UpdateStore {
    static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    static final String CHECK="autoCheck", WIFI="autoWifi", STATUS="status", DATE="checkedAt",
            AVAILABLE="available", HASH="hash", READY="ready", SIZE="size";
    private UpdateStore() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("app_updates",Context.MODE_PRIVATE);
    }

    static String installed(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;
        } catch (PackageManager.NameNotFoundException ex) { throw new IllegalStateException(ex); }
    }

    static String available(Context c) {
        String version=prefs(c).getString(AVAILABLE,"");
        return !version.isEmpty() && UpdateSource.compare(version,installed(c))>0?version:"";
    }

    static File file(Context c,String hash) {
        if (!hash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Некорректный SHA-256");
        return new File(c.getCacheDir(),"kesha-"+hash+".apk");
    }

    static boolean ready(Context c) {
        SharedPreferences p=prefs(c);
        String version=available(c), hash=p.getString(HASH,"");
        return !version.isEmpty() && version.equals(p.getString(READY,""))
                && !hash.isEmpty() && file(c,hash).isFile();
    }

    static void refresh(Context c,UpdateSource source,boolean download,String requested) throws Exception {
        SharedPreferences p=prefs(c);
        UpdateSource.Release release=source.latest(installed(c));
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        String version=release==null?"":release.version;
        String old=p.getString(HASH,"");
        boolean keep=release!=null && release.hash.equals(old) && version.equals(p.getString(READY,""))
                && file(c,old).isFile();
        SharedPreferences.Editor edit=p.edit().putString(AVAILABLE,version)
                .putInt(SIZE,release==null?0:release.size).putLong(DATE,System.currentTimeMillis())
                .remove(STATUS);
        if (!keep) edit.remove(READY).remove(HASH);
        // Фоновую задачу система может завершить сразу после возврата.
        if (!edit.commit()) throw new IOException("Не удалось сохранить результат проверки");
        if (!keep && !old.isEmpty()) file(c,old).delete();
        if (!download || release==null || keep || (requested!=null && !version.equals(requested))) return;
        File tmp=File.createTempFile("update-",".apk",c.getCacheDir());
        try {
            try (FileOutputStream stream=new FileOutputStream(tmp)) { source.download(release,stream); }
            verify(c,tmp,version,release.hash);
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            if (!tmp.renameTo(file(c,release.hash))) throw new IOException("Не удалось сохранить обновление");
            if (!p.edit().putString(READY,version).putString(HASH,release.hash).commit()) {
                file(c,release.hash).delete();
                throw new IOException("Не удалось сохранить сведения об обновлении");
            }
        } finally { tmp.delete(); }
    }

    static void failure(Context c,Exception ex) {
        String message=ex instanceof SecurityException
                ?"Файл не прошёл проверку. Установка заблокирована."
                :"Не удалось получить обновление. Проверьте сеть и повторите позже.";
        prefs(c).edit().putString(STATUS,message).apply();
    }

    static String sha256(File apk) throws IOException {
        MessageDigest sha;
        try { sha=MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        try (FileInputStream stream=new FileInputStream(apk)) {
            byte[] buf=new byte[32768];
            int n;
            while ((n=stream.read(buf))!=-1) sha.update(buf,0,n);
        }
        StringBuilder text=new StringBuilder(64);
        for (byte b:sha.digest()) text.append(Character.forDigit((b&255)>>4,16)).append(Character.forDigit(b&15,16));
        return text.toString();
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signers(PackageInfo info) {
        if (Build.VERSION.SDK_INT>=28)
            return info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();
        return info.signatures;
    }

    @SuppressWarnings("deprecation")
    private static long code(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
    }

    @SuppressWarnings("deprecation")
    static void verify(Context c,File apk,String version,String hash) throws IOException,PackageManager.NameNotFoundException {
        if (apk.length()<1 || apk.length()>UpdateSource.APK_LIMIT || !sha256(apk).equals(hash))
            throw new SecurityException("SHA-256");
        PackageManager pm=c.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo target=pm.getPackageArchiveInfo(apk.getAbsolutePath(),flags);
        if (target==null || !c.getPackageName().equals(target.packageName)) throw new SecurityException("packageName");
        PackageInfo current=pm.getPackageInfo(c.getPackageName(),flags);
        if (code(target)<=code(current)) throw new SecurityException("versionCode");
        if (!version.equals(target.versionName) || UpdateSource.compare(version,current.versionName)<=0)
            throw new SecurityException("versionName");
        Signature[] a=signers(current), b=signers(target);
        if (a==null || b==null || a.length==0 || a.length!=b.length
                || !new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))
            throw new SecurityException("certificate");
    }
}
