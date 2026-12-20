package ru.cashback.widget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;

/** Кнопки живут в RemoteViews лаунчера. Каждый экземпляр хранит свой запрос и раскладку. */
final class WidgetKeys {
    static final String ACTION="ru.cashback.widget.TYPE_QUERY";
    private static final String[] LANGUAGE={"АБ","AB","12"};

    static PendingIntent button(Context c,int id,String key) {
        Intent target=new Intent(c,CashWidget.class).setAction(ACTION)
                .setData(new Uri.Builder().scheme("cashback").authority("keyboard")
                        .appendPath(Integer.toString(id)).appendPath(key).build())
                .putExtra("id",id).putExtra("key",key);
        return PendingIntent.getBroadcast(c,0,target,PendingIntent.FLAG_IMMUTABLE);
    }

    private static int alphabet(SharedPreferences p,int id) {
        return Math.floorMod(p.getInt("alphabet"+id,0),LANGUAGE.length);
    }

    static void press(Context c,int id,String key) {
        if (key==null) return;
        SharedPreferences p=Store.prefs(c);
        SharedPreferences.Editor edit=p.edit();
        String query=p.getString("query"+id,"");
        int lang=alphabet(p,id);
        if ("open".equals(key)) {
            edit.putBoolean("typing"+id,true).remove("letters"+id);
        } else {
            if (!p.getBoolean("typing"+id,false)) return;
            if ("done".equals(key)) edit.remove("typing"+id).remove("letters"+id);
            else if ("language".equals(key)) edit.putInt("alphabet"+id,(lang+1)%LANGUAGE.length).remove("letters"+id);
            else if ("back".equals(key)) edit.putString("query"+id,LetterKeys.backspace(query)).remove("letters"+id);
            else if ("clear".equals(key)) edit.remove("query"+id).remove("letters"+id);
            else if ("root".equals(key)) edit.remove("letters"+id);
            else if (key.startsWith("key:")) {
                String letters=key.substring(4);
                if (letters.isEmpty() || !LetterKeys.ALPHABETS[lang].contains(letters)) return;
                if (letters.length()>1) edit.putString("letters"+id,letters);
                else edit.putString("query"+id,LetterKeys.append(query,letters)).remove("letters"+id);
            } else return;
        }
        edit.apply();
        CashWidget.update(c,id);
    }

    static boolean render(Context c,RemoteViews view,int id,int width) {
        SharedPreferences p=Store.prefs(c);
        boolean typing=p.getBoolean("typing"+id,false);
        view.setViewVisibility(R.id.widget_header,typing?View.GONE:View.VISIBLE);
        view.setViewVisibility(R.id.keyboard,typing?View.VISIBLE:View.GONE);
        if (!typing) return false;
        int lang=alphabet(p,id);
        String query=p.getString("query"+id,"");
        String subset=p.getString("letters"+id,"");
        view.setTextViewText(R.id.typing_text,query.isEmpty()?c.getString(R.string.search_hint):query);
        view.setContentDescription(R.id.typing_text,query.isEmpty()?"Поиск по категориям":"Запрос: "+query);
        if (!WidgetTheme.automatic(c)) view.setTextColor(R.id.typing_text,color(c));
        view.removeAllViews(R.id.typing_tools);
        view.removeAllViews(R.id.key_row);
        key(c,view,id,true,"⌫","Удалить последний символ","back");
        key(c,view,id,true,"×","Очистить запрос","clear");
        key(c,view,id,true,"✓",c.getString(R.string.close_search),"done");
        if (subset.isEmpty()) key(c,view,id,false,LANGUAGE[lang],"Сменить раскладку","language");
        else key(c,view,id,false,"‹","Вернуться к алфавиту","root");
        int columns=Math.max(2,Math.min(9,(width-(width<210?14:28))/34-1));
        String choices=subset.isEmpty()?LetterKeys.ALPHABETS[lang]:subset;
        for (String part:LetterKeys.groups(choices,columns)) {
            String description=part.equals(" ")?"Пробел":part.length()==1?"Ввести "+part:"Буквы: "+part.trim();
            key(c,view,id,false,LetterKeys.label(part),description,"key:"+part);
        }
        return true;
    }

    private static int color(Context c) { return WidgetTheme.light(c)?0xff344a65:0xffc3d5ef; }

    private static void key(Context c,RemoteViews parent,int id,boolean tool,String text,String description,String action) {
        RemoteViews item=new RemoteViews(c.getPackageName(),tool?R.layout.widget_key_action:R.layout.widget_key);
        item.setTextViewText(R.id.key,text);
        item.setContentDescription(R.id.key,description);
        if (!WidgetTheme.automatic(c)) item.setTextColor(R.id.key,color(c));
        item.setOnClickPendingIntent(R.id.key,button(c,id,action));
        parent.addView(tool?R.id.typing_tools:R.id.key_row,item);
    }
}
