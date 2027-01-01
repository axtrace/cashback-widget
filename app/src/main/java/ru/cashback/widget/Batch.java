package ru.cashback.widget;

import java.util.*;

final class Batch {
    private Batch() {}

    static String common(List<Offer> entries,boolean card) {
        String found="";
        for (Offer o:entries) {
            String value=card?o.card:o.bank;
            if (value.isEmpty()) continue;
            if (!found.isEmpty() && !Book.key(value).equals(Book.key(found))) return "";
            found=value;
        }
        return found;
    }

    /** Не заменяем разные известные карты или сроки при заполнении пропусков. */
    static List<Offer> applied(List<Offer> entries,String bank,String card,String from,String to,boolean correctBank) {
        bank=bank.trim();
        card=card.trim();
        if (bank.isEmpty()) throw new IllegalArgumentException("Введите банк");
        String start=Book.iso(from.trim()),end=Book.iso(to.trim());
        List<Offer> next=new ArrayList<>();
        for (Offer old:entries) {
            Offer o=old.copy();
            if (!correctBank && !old.bank.isEmpty() && !Book.key(old.bank).equals(Book.key(bank)))
                throw new IllegalArgumentException("В группе есть другой банк. Проверьте выбор снимков");
            o.bank=bank;
            if (!Book.key(old.bank).equals(Book.key(bank))) o.program="";
            if (!card.isEmpty() && !o.card.isEmpty() && !Book.key(o.card).equals(Book.key(card)))
                throw new IllegalArgumentException("В группе разные карты. Оставьте карту пустой или выберите снимки одной карты");
            if (o.card.isEmpty()) o.card=card;
            if (o.start.isEmpty()) o.start=start;
            if (o.end.isEmpty()) o.end=end;
            if (!o.end.isEmpty()) o.condition=o.condition.replaceFirst("(?: · )?В [а-яё]+ · уточните год$","");
            next.add(Book.checked(o,true));
        }
        return next;
    }
}
