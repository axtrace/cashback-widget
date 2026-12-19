package ru.cashback.widget;

import android.content.Context;
import android.graphics.Color;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Локальные подписи и цвета. Этот справочник не участвует в сравнении предложений. */
final class IconPack {
    static final int LIMIT=32768;
    private static final String KEY="localBankIcons";
    static final class Badge {
        final String initials;
        final int color, ink;
        Badge(String symbol,int background) {
            initials=symbol;
            color=background;
            ink=Color.luminance(background)>.18 ? 0xff000000 : 0xffffffff;
        }
    }
    private final Map<String,Badge> byName=new HashMap<>();
    private String source="";
    private int count;
    private static IconPack cache=new IconPack();

    Badge find(String bank) { return byName.get(Book.key(bank)); }
    int size() { return count; }
    static synchronized IconPack current(Context context) {
        String data=Store.prefs(context).getString(KEY,"");
        if (!cache.source.equals(data)) {
            try { cache=data.isEmpty()?new IconPack():parse(data); }
            catch (IOException | RuntimeException e) { cache=new IconPack(); }
        }
        return cache;
    }
    static synchronized boolean set(Context context,IconPack pack) {
        if (!Store.prefs(context).edit().putString(KEY,pack.source).commit()) return false;
        cache=pack;
        return true;
    }

    static IconPack read(InputStream input) throws IOException {
        if (input==null) throw new IOException("Файл недоступен");
        byte[] buffer=new byte[LIMIT+1];
        int used=0;
        while (used<buffer.length) {
            int n=input.read(buffer,used,buffer.length-used);
            if (n<0) break;
            if (n==0) throw new IOException("Ошибка чтения");
            used+=n;
        }
        if (used>LIMIT) throw new IllegalArgumentException("Файл больше 32 КБ");
        return parse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buffer,0,used)).toString());
    }
    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Проверьте названия, инициалы, цвета и синонимы в JSON");
    }
    private static String value(JsonReader reader) throws IOException {
        require(reader.peek()==JsonToken.STRING);
        String s=reader.nextString().trim();
        require(!s.isEmpty() && s.length()<=64 && !s.matches("(?s).*[\\p{Cc}\\p{Cf}].*"));
        return s;
    }
    static IconPack parse(String data) throws IOException {
        IconPack pack=new IconPack();
        try (JsonReader r=new JsonReader(new StringReader(data))) {
            r.setLenient(false);
            r.beginArray();
            while (r.hasNext()) {
                require(++pack.count<=100);
                r.beginObject();
                Set<String> fields=new HashSet<>();
                String name=null, initials=null, color=null;
                List<String> aliases=new ArrayList<>();
                while (r.hasNext()) {
                    String field=r.nextName();
                    require(fields.add(field));
                    switch (field) {
                        case "name": name=value(r); break;
                        case "initials": initials=value(r); break;
                        case "color": color=value(r); break;
                        case "aliases":
                            r.beginArray();
                            while (r.hasNext()) { require(aliases.size()<10); aliases.add(value(r)); }
                            r.endArray();
                            break;
                        default: throw new IllegalArgumentException("В JSON есть неподдерживаемые поля");
                    }
                }
                r.endObject();
                require(name!=null && initials!=null && initials.matches("[A-Za-zА-Яа-яЁё0-9]{1,3}")
                        && color!=null && color.matches("#[a-fA-F0-9]{6}"));
                Badge badge=new Badge(initials.toUpperCase(Locale.ROOT),Color.parseColor(color));
                aliases.add(name);
                for (String alias:aliases) {
                    require(alias.matches("(?s).*[\\p{L}\\p{Nd}].*"));
                    if (pack.byName.put(Book.key(alias),badge)!=null)
                        throw new IllegalArgumentException("В JSON повторяется название или синоним банка");
                }
            }
            r.endArray();
            require(pack.count>0 && r.peek()==JsonToken.END_DOCUMENT);
        } catch (IllegalStateException e) { throw new IOException("Неверная структура JSON",e); }
        pack.source=data;
        return pack;
    }
}
