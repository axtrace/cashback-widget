package ru.cashback.widget;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.*;

/** Доступ по разовому гранту к конкретному проверенному APK, без произвольных путей. */
public final class UpdateProvider extends ContentProvider {
    static final String APK="application/vnd.android.package-archive";

    static Uri uri(Context c,String hash) {
        return new Uri.Builder().scheme("content").authority(c.getPackageName()+".updates")
                .appendPath(hash).appendPath("Kesha.apk").build();
    }

    private File resolve(Uri uri) {
        Context c=getContext();
        if (c==null) return null;
        String hash=UpdateStore.prefs(c).getString(UpdateStore.HASH,"");
        if (hash.isEmpty() || !uri(c,hash).equals(uri) || !UpdateStore.ready(c)) return null;
        return UpdateStore.file(c,hash);
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return resolve(uri)==null?null:APK; }

    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        File apk=resolve(uri);
        if (!"r".equals(mode) || apk==null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(apk,ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort) {
        File apk=resolve(uri);
        if (apk==null) return null;
        String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(columns,1);
        MatrixCursor.RowBuilder row=cursor.newRow();
        for (String column:columns) {
            if (OpenableColumns.DISPLAY_NAME.equals(column)) row.add("Kesha.apk");
            else if (OpenableColumns.SIZE.equals(column)) row.add(apk.length());
            else row.add(null);
        }
        return cursor;
    }

    @Override public Uri insert(Uri uri,ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri,String s,String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri,ContentValues v,String s,String[] args) { throw new UnsupportedOperationException(); }
}
