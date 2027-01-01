package ru.cashback.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class BankNames {
    private static final String HISTORY = "bankNameHistory";
    private static final Pattern DASHES = Pattern.compile("\\p{Pd}");

    static List<String> options(Context context, List<Offer> saved) {
        Map<String, String> unique = new LinkedHashMap<>();
        try (BufferedReader input = new BufferedReader(new InputStreamReader(context.getAssets().open("banks.txt"),
                StandardCharsets.UTF_8))) {
            for (String line; (line = input.readLine()) != null;) add(unique, line);
        } catch (IOException ignored) {
            // Локальные имена доступны и без встроенного справочника.
        }
        for (Offer offer : saved) add(unique, offer.bank);
        for (String name : history(context)) add(unique, name);
        List<String> display = new ArrayList<>(unique.values());
        Collator russian = Collator.getInstance(new Locale("ru", "RU"));
        display.sort((a, b) -> {
            int order = russian.compare(a, b);
            return order != 0 ? order : a.compareTo(b);
        });
        return display;
    }

    static void remember(Context context, List<Offer> saved) {
        Set<String> history = history(context);
        Map<String, String> unique = new LinkedHashMap<>();
        for (String name : history) add(unique, name);
        for (Offer offer : saved) add(unique, offer.bank);
        Set<String> next = new HashSet<>(unique.values());
        if (!next.equals(history)) Store.prefs(context).edit().putStringSet(HISTORY, next).apply();
    }

    private static Set<String> history(Context context) {
        SharedPreferences prefs = Store.prefs(context);
        return new HashSet<>(prefs.getStringSet(HISTORY, Collections.emptySet()));
    }

    private static void add(Map<String, String> unique, String name) {
        String identity = identity(name);
        if (!identity.isEmpty()) unique.putIfAbsent(identity, name.trim());
    }

    private static String identity(String name) { return Book.key(name).replace(" ", ""); }

    private static String searchKey(String name) { return DASHES.matcher(identity(name)).replaceAll(""); }

    private static String alias(String name) {
        switch (identity(name)) {
            case "мкб": return "московскийкредитныйбанк";
            case "ozonбанк": return "озонбанк";
            case "т-банк": return "тинькоффбанк";
            case "псб": return "промсвязьбанк";
            default: return "";
        }
    }

    static List<String> search(List<String> options, CharSequence input) {
        String query = searchKey(input == null ? "" : input.toString());
        if (query.isEmpty()) return new ArrayList<>(options);
        List<String> matching = new ArrayList<>();
        List<String> containing = new ArrayList<>();
        for (String name : options) {
            String key = searchKey(name);
            String alternate = alias(name);
            if (key.startsWith(query) || alternate.startsWith(query)) matching.add(name);
            else if (key.contains(query) || alternate.contains(query)) containing.add(name);
        }
        matching.addAll(containing);
        return matching;
    }

    static ArrayAdapter<String> adapter(Context context, List<Offer> saved) {
        return adapterForNames(context,options(context,saved));
    }

    static ArrayAdapter<String> adapterForNames(Context context, List<String> names) {
        return new ArrayAdapter<String>(context, android.R.layout.simple_dropdown_item_1line) {
            private final Filter bankFilter = new Filter() {
                @Override protected FilterResults performFiltering(CharSequence constraint) {
                    List<String> result = search(names, constraint);
                    FilterResults filter = new FilterResults();
                    filter.values = result;
                    filter.count = result.size();
                    return filter;
                }

                @Override @SuppressWarnings("unchecked")
                protected void publishResults(CharSequence constraint, FilterResults result) {
                    setNotifyOnChange(false);
                    clear();
                    if (result.values != null) addAll((List<String>) result.values);
                    if (result.count == 0) notifyDataSetInvalidated();
                    else notifyDataSetChanged();
                }
            };

            @Override public Filter getFilter() { return bankFilter; }
        };
    }
}
