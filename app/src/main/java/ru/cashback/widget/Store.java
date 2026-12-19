package ru.cashback.widget;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.time.*;
import java.util.*;

final class Store {
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cashback", Context.MODE_PRIVATE);
    }

    static synchronized ArrayList<Offer> load(Context c) {
        ArrayList<Offer> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(c).getString("offers", "[]"));
            for (int i=0; i<array.length(); i++) {
                JSONObject j = array.getJSONObject(i);
                Offer o = new Offer();
                o.program = j.optString("program","");
                o.kind = j.optString("kind","Категория");
                o.bank = j.getString("bank");
                o.card = j.getString("card");
                o.category = j.getString("category");
                o.rate = j.getString("rate");
                o.condition = j.getString("condition");
                o.start = j.getString("start");
                o.end = j.getString("end");
                result.add(Book.validated(o));
            }
        } catch (JSONException | IllegalArgumentException ex) {
            throw new IllegalStateException("Не удалось прочитать сохранённые предложения", ex);
        }
        SharedPreferences store=prefs(c);
        if (!store.getBoolean("periodsV2",false)) {
            // В старой базе нет времени импорта. Фиксируем год один раз при обновлении.
            LocalDate anchor=LocalDate.now();
            boolean changed=false;
            for (Offer o:result) changed |= Parser.migrate(o,anchor);
            if (changed) {
                if (!save(c,result)) throw new IllegalStateException("Не удалось обновить сроки");
            } else store.edit().putBoolean("periodsV2",true).apply();
        }
        return result;
    }

    static synchronized boolean save(Context c, List<Offer> items) {
        JSONArray array = new JSONArray();
        try {
            for (Offer o : items) {
                array.put(new JSONObject().put("program",o.program).put("kind",o.kind).put("bank",o.bank).put("card",o.card)
                        .put("category",o.category).put("rate",o.rate).put("condition",o.condition)
                        .put("start",o.start).put("end",o.end));
            }
        } catch (JSONException ex) { return false; }
        if (!prefs(c).edit().putString("offers",array.toString()).putBoolean("periodsV2",true).commit()) return false;
        BankNames.remember(c,items);
        return true;
    }
}
