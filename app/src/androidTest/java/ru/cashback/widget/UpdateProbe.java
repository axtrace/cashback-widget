package ru.cashback.widget;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;

/** Локальный тест. Серверы заменены ответами в памяти. Тестовые APK в репозиторий не входят. */
final class UpdateProbe {
    private static final String CDN="https://release-assets.githubusercontent.com/github-production-release-asset/42/ab-cd?test=1";
    private static final String HASH="1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";
    private static final String ASSET=UpdateSource.ROOT+"v1.5/Kesha-1.5.apk";
    private static int count;

    private static void check(boolean ok,String name) {
        if (!ok) throw new AssertionError("Обновления · "+name);
        count++;
    }

    private interface Case { void run() throws Exception; }
    private static void reject(Case run,String name) throws Exception {
        try { run.run(); }
        catch (IOException | JSONException | IllegalArgumentException expected) { count++; return; }
        throw new AssertionError("Не отклонено · "+name);
    }

    private static class Reply extends HttpsURLConnection {
        final InputStream input;
        final String redirect;
        long declared=-1;
        int code;
        Reply(URL url,InputStream data,String to) {
            super(url);
            input=data;
            redirect=to;
            code=to==null?200:302;
        }
        Reply(URL url,String data) {
            this(url,new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)),null);
        }
        @Override public int getResponseCode() {
            if (getInstanceFollowRedirects() || getConnectTimeout()<=0 || getReadTimeout()<=0 || getUseCaches())
                throw new AssertionError("Небезопасные настройки соединения");
            return code;
        }
        @Override public String getHeaderField(String key) { return "Location".equals(key)?redirect:null; }
        @Override public long getContentLengthLong() { return declared; }
        @Override public InputStream getInputStream() { return input; }
        @Override public String getCipherSuite() { return ""; }
        @Override public Certificate[] getLocalCertificates() { return null; }
        @Override public Certificate[] getServerCertificates() { return null; }
        @Override public void connect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() {}
    }

    private static String manifest(long size,String hash) throws JSONException {
        JSONObject doc=new JSONObject().put("tag_name","v1.5").put("draft",false).put("prerelease",false);
        JSONObject apk=new JSONObject().put("name","Kesha-1.5.apk").put("state","uploaded")
                .put("browser_download_url",ASSET).put("size",size);
        if (hash!=null) apk.put("digest","sha256:"+hash);
        JSONObject sums=new JSONObject().put("name","SHA256SUMS").put("state","uploaded")
                .put("browser_download_url",UpdateSource.ROOT+"v1.5/SHA256SUMS").put("size",200);
        return doc.put("assets",new org.json.JSONArray().put(apk).put(sums)).toString();
    }

    private static void network() throws Exception {
        check(UpdateSource.compare("1.10","1.9")>0 && UpdateSource.compare("1.4.0","1.4")==0
                && UpdateSource.compare("1.4.1","1.4")>0,"числовые версии");
        reject(()->UpdateSource.compare("1.5-beta","1.4"),"бета");
        String meta=manifest(3,HASH);
        UpdateSource source=new UpdateSource(url->{
            if (UpdateSource.LATEST.equals(url.toString())) return new Reply(url,meta);
            if (ASSET.equals(url.toString())) return new Reply(url,null,CDN);
            if (CDN.equals(url.toString())) return new Reply(url,"apk");
            throw new AssertionError("Неверный URL");
        });
        UpdateSource.Release release=source.latest("1.4");
        check(release.size==3 && HASH.equals(release.hash) && "1.5".equals(release.version),"digest");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        source.download(release,bytes);
        check("apk".equals(bytes.toString("UTF-8")),"разрешённый редирект");
        String fallback=manifest(3,null),sums=HASH+"  Kesha-1.5.apk\n";
        UpdateSource legacy=new UpdateSource(url->new Reply(url,url.toString().equals(UpdateSource.LATEST)?fallback:sums));
        check(legacy.latest("1.4").hash.equals(HASH),"SHA256SUMS");
        UpdateSource older=new UpdateSource(url->{
            if (!UpdateSource.LATEST.equals(url.toString())) throw new AssertionError("Лишняя загрузка");
            return new Reply(url,fallback);
        });
        check(older.latest("1.5")==null && older.latest("2.0")==null,"нет загрузки старой/текущей версии");
        reject(()->UpdateSource.checksum(sums+sums,"Kesha-1.5.apk"),"неоднозначный SHA-256");
        reject(()->UpdateSource.checksum(sums,"Kesha-1.4.apk"),"другой файл");
        for (String invalid:new String[]{meta.replace("false","true"),manifest(0,HASH),
                manifest(1L+UpdateSource.APK_LIMIT,HASH),manifest(3,"abc"),meta.replace("github.com","example.org"),
                meta.replace("uploaded","starter"),"[]","{","{}"})
            reject(()->new UpdateSource(url->new Reply(url,invalid)).latest("1.4"),"метаданные");
        for (String bad:new String[]{"http://github.com/x",CDN.replace("https:","http:"),
                CDN.replace(".com",".com.evil.test"),CDN.replace("https://","https://u@"),
                CDN.replace(".com/",".com:8443/"),CDN.replace("ab-cd","../other"),CDN+"#fragment",
                "https://github.com/other/example","/outside"}) {
            reject(()->new UpdateSource(url->new Reply(url,null,bad)).download(release,bytes),"редирект");
        }
        reject(()->new UpdateSource(url->new Reply(url,null,CDN)).latest("1.4"),"редирект API");
        reject(()->new UpdateSource(url->new Reply(url,null,CDN)).download(release,bytes),"цикл редиректов");
        reject(()->new UpdateSource(url->{ throw new UnknownHostException(); }).latest("1.4"),"нет сети");
        reject(()->new UpdateSource(url->{ throw new SocketTimeoutException(); }).latest("1.4"),"таймаут");
        reject(()->new UpdateSource(url->{ Reply r=new Reply(url,meta); r.code=403; return r; }).latest("1.4"),"HTTP 403");
        reject(()->new UpdateSource(url->{ Reply r=new Reply(url,meta); r.declared=999999; return r; }).latest("1.4"),"Content-Length");
        reject(()->new UpdateSource(url->new Reply(url,"abcd")).download(release,bytes),"лишние байты");
        reject(()->new UpdateSource(url->new Reply(url,"ab")).download(release,bytes),"неполный APK");
    }

    private static void expectSecurity(Context c,File apk,String version,String hash,String expected) throws Exception {
        try { UpdateStore.verify(c,apk,version,hash); }
        catch (SecurityException ex) { check(expected.equals(ex.getMessage()),expected+" вместо "+ex.getMessage()); return; }
        throw new AssertionError("Не отклонено · "+expected);
    }

    static String run(Context test,Context target) throws Exception {
        count=0;
        network();
        File current=new File(target.getApplicationInfo().sourceDir);
        expectSecurity(target,current,UpdateStore.installed(target),UpdateStore.sha256(current),"versionCode");
        expectSecurity(target,current,"1.5",HASH,"SHA-256");
        Intent intent=UpdateActivity.installIntent(target,HASH);
        check(Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getFlags()==Intent.FLAG_GRANT_READ_URI_PERMISSION
                && "content".equals(intent.getScheme()) && UpdateProvider.APK.equals(intent.getType()),"доступ только на чтение");
        if (!Arrays.asList(test.getAssets().list("update")).contains("good.apk"))
            return "Обновления · "+count+" проверок, внешних тестовых APK нет";
        String[] cases={"old","foreign","wrong-key","good"};
        String[] expected={"versionCode","packageName","certificate",""};
        for (int i=0;i<cases.length;i++) {
            File tmp=File.createTempFile("probe-",".apk",target.getCacheDir());
            try {
                try (InputStream input=test.getAssets().open("update/"+cases[i]+".apk");
                     OutputStream out=new FileOutputStream(tmp)) {
                    byte[] buf=new byte[32768];
                    int n;
                    while ((n=input.read(buf))!=-1) out.write(buf,0,n);
                }
                String sha=UpdateStore.sha256(tmp);
                if (i<3) {
                    expectSecurity(target,tmp,"1.5",sha,expected[i]);
                    continue;
                }
                expectSecurity(target,tmp,"1.6",sha,"versionName");
                String meta=manifest(tmp.length(),sha);
                UpdateSource source=new UpdateSource(url->{
                    if (url.toString().equals(UpdateSource.LATEST)) return new Reply(url,meta);
                    if (url.toString().equals(ASSET)) return new Reply(url,new FileInputStream(tmp),null);
                    throw new AssertionError("Лишний запрос");
                });
                UpdateStore.refresh(target,source,false,null);
                check("1.5".equals(UpdateStore.available(target)),"доступна версия 1.5");
                UpdateStore.refresh(target,source,true,"1.5");
                check(UpdateStore.ready(target),"готова версия 1.5");
                Uri uri=UpdateProvider.uri(target,sha);
                try (ParcelFileDescriptor file=target.getContentResolver().openFileDescriptor(uri,"r")) {
                    check(file!=null && file.getStatSize()==tmp.length(),"установщик читает проверенный файл");
                }
                reject(()->target.getContentResolver().openFileDescriptor(uri,"w"),"запись в APK");
                reject(()->target.getContentResolver().openFileDescriptor(Uri.withAppendedPath(uri,"a"),"r"),"произвольный путь");
            } finally { tmp.delete(); }
        }
        return "Обновления · "+count+" проверок, 4 тестовых APK, версия 1.5 готова";
    }
}
