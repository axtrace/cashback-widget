package ru.cashback.widget;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.time.LocalDate;
import java.util.*;

final class Reader implements AutoCloseable {
    private final TessBaseAPI tess;
    private final String path;
    private TessBaseAPI english;

    private TessBaseAPI latin() {
        if (english==null) {
            english=new TessBaseAPI();
            if (!english.init(path,"eng+rus")) {
                english.recycle();
                english=null;
                return tess;
            }
        }
        return english;
    }

    static final class Page {
        boolean imported=true;
        final String text;
        final String error;
        final List<Offer> drafts;
        Page(String text) {
            this(text,"");
        }
        private Page(String text,String error) {
            this.text = text==null?"":text;
            this.error = error;
            drafts = Parser.parseOcr(this.text,LocalDate.now());
            normalize(); 
        }
        private void normalize() {
            for (Offer o:drafts) CategoryDictionary.normalizeOcr(o);
        }
        static Page failed(String error) { return new Page("",error); }
    }

    Reader(Context c) throws IOException {
        File root = new File(c.getNoBackupFilesDir(),"ocr");
        File folder = new File(root,"tessdata");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException();
        for (String language : new String[]{"rus","eng"}) {
            File model = new File(folder,language+".traineddata");
            if (!model.exists()) {
                File tmp = File.createTempFile("rus",".part",folder);
                try (InputStream in = c.getAssets().open(model.getName());
                     OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buffer = new byte[65536];
                    int n;
                    while ((n = in.read(buffer)) != -1) out.write(buffer,0,n);
                }
                if (!tmp.renameTo(model) && !model.exists()) throw new IOException();
            }
        }
        tess = new TessBaseAPI();
        path=root.getAbsolutePath();
        if (!tess.init(path,"rus+eng")) {
            tess.recycle();
            throw new IOException();
        }
    }

    private static Bitmap decode(Context c, Uri uri) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream input = c.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input,null,opts);
        }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) throw new IOException();
        opts.inJustDecodeBounds = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        opts.inSampleSize = 1;
        while ((long)opts.outWidth * opts.outHeight / opts.inSampleSize / opts.inSampleSize > 4500000
                || Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize > 6000)
            opts.inSampleSize *= 2;
        try (InputStream input = c.getContentResolver().openInputStream(uri)) {
            Bitmap image = BitmapFactory.decodeStream(input,null,opts);
            if (image == null) throw new IOException();
            return image;
        }
    }

    Page read(Context c, Uri uri) throws IOException {
        if (!ScreenshotPicker.canRead(c,uri)) throw new IOException();
        return scan(decode(c,uri));
    }

    Page scan(Bitmap image) {
        try {
            tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK); // один блок с сохранением строк
            tess.setImage(image);
            Page page = new Page(tess.getUTF8Text());
            List<Offer> columns = new Columns(tess,image,page.text,this::latin).parse();
            if (!columns.isEmpty()) {
                for (Offer o:columns) CategoryDictionary.normalizeOcr(o);
                List<Offer> merged=OcrMerge.combine(page.drafts,columns);
                page.drafts.clear();
                page.drafts.addAll(merged);
                return page;
            }
            if (page.drafts.isEmpty()) {
                tess.setImage(image);
                tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT); // разреженная вёрстка
                Page sparse = new Page(tess.getUTF8Text());
                if (!sparse.drafts.isEmpty() || sparse.text.length()>page.text.length()) return sparse;
            }
            return page;
        } finally {
            tess.clear();
            image.recycle();
        }
    }

    public void close() { tess.recycle(); if (english!=null) english.recycle(); }
}
