package ru.cashback.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/** Единственный источник обновлений. Ссылки из JSON только сравниваем с ожидаемыми. */
final class UpdateSource {
    static final String LATEST="https://api.github.com/repos/axtrace/cashback-widget/releases/latest";
    static final String ROOT="https://github.com/axtrace/cashback-widget/releases/download/";
    static final int APK_LIMIT=64*1024*1024, META_LIMIT=256*1024, HASH_LIMIT=16*1024;
    private static final String PART="(?:0|[1-9][0-9]{0,7})";
    private static final Pattern VERSION=Pattern.compile(PART+"\\."+PART+"(?:\\."+PART+")?");
    private static final Pattern SUM=Pattern.compile("([A-Fa-f0-9]{64})[ \\t]+\\*?(\\S+)");
    private static final Pattern ASSET=Pattern.compile(Pattern.quote(ROOT)+"v("+VERSION+")/(?:SHA256SUMS|Kesha-\\1\\.apk)");
    interface Connection { URLConnection open(URL url) throws IOException; }
    private final Connection connection;
    UpdateSource(Connection connection) { this.connection=connection; }

    static final class Release {
        final String version, hash;
        final int size;
        Release(String version,String hash,int size) {
            this.version=version;
            this.hash=hash;
            this.size=size;
        }
    }

    static int compare(String a,String b) {
        if (!VERSION.matcher(a).matches() || !VERSION.matcher(b).matches())
            throw new IllegalArgumentException("Некорректная версия");
        String[] x=a.split("\\."),y=b.split("\\.");
        for (int i=0;i<3;i++) {
            int diff=Integer.compare(i<x.length?Integer.parseInt(x[i]):0,
                    i<y.length?Integer.parseInt(y[i]):0);
            if (diff!=0) return diff;
        }
        return 0;
    }

    Release latest(String installed) throws IOException, JSONException {
        JSONObject data=new JSONObject(text(LATEST,META_LIMIT));
        if (!Boolean.FALSE.equals(data.get("draft")) || !Boolean.FALSE.equals(data.get("prerelease")))
            throw new IOException("Ожидался стабильный выпуск");
        String tag=data.getString("tag_name");
        if (!tag.startsWith("v")) throw new IOException("Неизвестный тег");
        String version=tag.substring(1);
        // Старый выпуск не вызывает ни запроса контрольных сумм, ни загрузки APK.
        if (compare(version,installed)<=0) return null;
        JSONArray assets=data.getJSONArray("assets");
        String name="Kesha-"+version+".apk";
        JSONObject apk=asset(assets,tag,name,APK_LIMIT);
        String hash;
        if (!apk.isNull("digest")) {
            String digest=apk.getString("digest");
            if (!digest.matches("sha256:[a-fA-F0-9]{64}")) throw new IOException("Некорректный SHA-256");
            hash=digest.substring(7).toLowerCase(Locale.ROOT);
        } else {
            asset(assets,tag,"SHA256SUMS",HASH_LIMIT);
            hash=checksum(text(ROOT+tag+"/SHA256SUMS",HASH_LIMIT),name);
        }
        return new Release(version,hash,apk.getInt("size"));
    }

    private static JSONObject asset(JSONArray assets,String tag,String name,int limit) throws JSONException,IOException {
        JSONObject result=null;
        for (int i=0;i<assets.length();i++) {
            JSONObject item=assets.getJSONObject(i);
            if (!name.equals(item.getString("name"))) continue;
            if (result!=null || !"uploaded".equals(item.getString("state"))
                    || !(ROOT+tag+"/"+name).equals(item.getString("browser_download_url"))
                    || item.getLong("size")<1 || item.getLong("size")>limit)
                throw new IOException("Неверные сведения о файле");
            result=item;
        }
        if (result==null) throw new IOException("Нет файла выпуска");
        return result;
    }

    static String checksum(String sums,String name) throws IOException {
        String result=null;
        for (String line:sums.split("\\r?\\n")) {
            Matcher m=SUM.matcher(line);
            if (m.matches() && name.equals(m.group(2))) {
                if (result!=null) throw new IOException("Два значения SHA-256");
                result=m.group(1).toLowerCase(Locale.ROOT);
            }
        }
        if (result==null) throw new IOException("Нет SHA-256");
        return result;
    }

    void download(Release release,OutputStream out) throws IOException {
        if (release.size<1 || release.size>APK_LIMIT) throw new IOException("Превышен размер файла");
        int count=fetch(ROOT+"v"+release.version+"/Kesha-"+release.version+".apk",
                release.size,out,180);
        if (count!=release.size) throw new EOFException("Загрузка прервалась");
    }

    private String text(String address,int limit) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        fetch(address,limit,out,30);
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }

    // GitHub выдаёт подписанный адрес своего CDN. Его параметры не сохраняем и не выводим.
    static boolean allowedCdn(String location) {
        if (location==null || location.length()>8192) return false;
        try {
            URI uri=new URI(location);
            return "https".equals(uri.getScheme())
                    && "release-assets.githubusercontent.com".equals(uri.getRawAuthority())
                    && uri.getRawFragment()==null
                    && uri.getRawPath().matches("/github-production-release-asset/[0-9]+/[a-zA-Z0-9-]+");
        } catch (URISyntaxException ignored) { return false; }
    }

    private int fetch(String address,int limit,OutputStream out,int seconds) throws IOException {
        boolean asset=ASSET.matcher(address).matches();
        if (!asset && !LATEST.equals(address)) throw new IOException("Адрес запрещён");
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(seconds);
        for (int redirects=0;redirects<=1;redirects++) {
            checkTime(deadline);
            HttpsURLConnection http=(HttpsURLConnection)connection.open(new URL(address));
            try {
                http.setInstanceFollowRedirects(false);
                http.setUseCaches(false);
                http.setConnectTimeout(10000);
                http.setReadTimeout(15000);
                http.setRequestProperty("User-Agent","Kesha-Android");
                http.setRequestProperty("Accept-Encoding","identity");
                int code=http.getResponseCode();
                if (code==302 || code==307 || code==301 || code==303 || code==308) {
                    address=http.getHeaderField("Location");
                    if (!asset || redirects!=0 || !allowedCdn(address)) throw new IOException("Переход запрещён");
                    continue;
                }
                long declared=http.getContentLengthLong();
                if (code!=200 || declared>limit) throw new IOException("Ошибка загрузки");
                try (InputStream input=http.getInputStream()) {
                    int total=0;
                    byte[] buffer=new byte[32768];
                    while (true) {
                        checkTime(deadline);
                        int n=input.read(buffer);
                        checkTime(deadline);
                        if (n<0) break;
                        if (n>limit-total) throw new IOException("Превышен размер файла");
                        out.write(buffer,0,n);
                        total+=n;
                    }
                    if (declared>=0 && total!=declared) throw new EOFException("Файл получен не полностью");
                    return total;
                }
            } finally { http.disconnect(); }
        }
        throw new IOException("Лишний переход");
    }

    private static void checkTime(long deadline) throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted() || System.nanoTime()-deadline>=0)
            throw new InterruptedIOException("Загрузка остановлена");
    }
}
