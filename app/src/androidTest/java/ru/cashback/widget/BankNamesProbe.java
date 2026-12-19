package ru.cashback.widget;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

final class BankNamesProbe {
    static String verify(Context context) {
        String file = "bankNamesProbe-" + UUID.randomUUID();
        Context isolated = new ContextWrapper(context) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return context.getSharedPreferences(file, mode);
            }
        };
        try {
            List<String> builtin = BankNames.options(isolated, Collections.emptyList());
            if (builtin.size() < 300 || !builtin.contains("Яндекс Пэй") || !builtin.contains("Рокетбанк"))
                throw new AssertionError("Не загружен встроенный список банков");
            requireFirst(builtin, "московский кредитный", "МКБ");
            requireFirst(builtin, "озон", "Ozon Банк");
            requireFirst(builtin, "тинькофф", "Т-Банк");
            requireFirst(builtin, "промсвязь", "ПСБ");
            requireFirst(builtin, "т банк", "Т-Банк");
            if (!BankNames.search(builtin, "мтс").containsAll(Arrays.asList("МТС Банк", "МТС Деньги")))
                throw new AssertionError("МТС Банк и МТС Деньги должны подсказаться отдельно");

            Offer custom = custom("Банк Зелёный Остров");
            Offer variant = custom("БАНК\u00a0ЗЕЛЕНЫЙ  ОСТРОВ");
            Offer other = custom("Банк Зелёный-Остров");
            List<Offer> entries = Arrays.asList(custom, variant, other);
            if (!BankNames.search(builtin, "зеленый остров").isEmpty())
                throw new AssertionError("Несохранённое название попало в подсказки");
            List<String> fromOffers = BankNames.search(BankNames.options(isolated, entries), "зеленыйостров");
            if (!fromOffers.contains(custom.bank) || !fromOffers.contains(other.bank) || fromOffers.size() != 2)
                throw new AssertionError("Сохранённые названия, пробелы, регистр, ё и дефис");
            if (!Store.save(isolated, entries) || !Store.save(isolated, Collections.emptyList()))
                throw new AssertionError("Не удалось записать локальные примеры");
            List<String> historical = BankNames.search(BankNames.options(isolated, Collections.emptyList()), "ЗЕЛЕНЫЙ ОСТРОВ");
            if (!historical.equals(fromOffers) || !"БАНК\u00a0ЗЕЛЕНЫЙ  ОСТРОВ".equals(variant.bank))
                throw new AssertionError("Потеря истории или изменение исходного названия");
            return builtin.size()+" встроенных названий, поиск по синонимам, свои названия после сохранения";
        } finally {
            context.deleteSharedPreferences(file);
        }
    }

    private static Offer custom(String name) {
        Offer offer = new Offer();
        offer.bank = name;
        offer.category = "Супермаркеты";
        offer.rate = "5";
        return offer;
    }

    private static void requireFirst(List<String> list, String query, String expected) {
        List<String> matches = BankNames.search(list, query);
        if (matches.isEmpty() || !expected.equals(matches.get(0)))
            throw new AssertionError("Поиск «"+query+"» должен первым показать «"+expected+"»");
    }
}
