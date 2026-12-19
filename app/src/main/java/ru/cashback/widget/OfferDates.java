package ru.cashback.widget;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Для сохранённых предложений с проверенными датами в формате ISO. */
final class OfferDates {
    static final LocalDate LAST = LocalDate.of(9999, 12, 31);

    private OfferDates() {}

    static boolean expired(Offer offer, LocalDate today) {
        return !offer.end.isEmpty() && LocalDate.parse(offer.end).isBefore(today);
    }

    static int expiredCount(List<Offer> offers, LocalDate today) {
        int count = 0;
        for (Offer o : offers) if (expired(o, today)) count++;
        return count;
    }

    static List<Offer> expired(List<Offer> offers, LocalDate today) {
        return subset(offers, today, true);
    }

    static List<Offer> remaining(List<Offer> offers, LocalDate today) {
        return subset(offers, today, false);
    }

    private static List<Offer> subset(List<Offer> offers, LocalDate today, boolean expired) {
        List<Offer> result = new ArrayList<>();
        for (Offer o : offers) if (expired(o, today) == expired) result.add(o);
        return result;
    }

    static LocalDate earliestEnd(Offer o, LocalDate today) {
        LocalDate minimum = today;
        if (!o.start.isEmpty()) {
            LocalDate start = LocalDate.parse(o.start);
            if (start.isAfter(minimum)) minimum = start;
        }
        if (!o.end.isEmpty()) {
            LocalDate after = LocalDate.parse(o.end).plusDays(1);
            if (after.isAfter(minimum)) minimum = after;
        }
        return minimum;
    }

    static LocalDate suggestedEnd(Offer o, LocalDate today) {
        LocalDate minimum = earliestEnd(o, today);
        if (minimum.isAfter(LAST)) throw new IllegalArgumentException("Продлить срок больше нельзя");
        if (o.end.isEmpty()) return minimum.withDayOfMonth(minimum.lengthOfMonth());
        LocalDate previous = LocalDate.parse(o.end);
        LocalDate next = previous.plusMonths(1);
        // Для месячных предложений сохраняем конец месяца даже после февраля.
        if (previous.getDayOfMonth() == previous.lengthOfMonth())
            next = next.withDayOfMonth(next.lengthOfMonth());
        if (next.isBefore(minimum)) next = minimum.withDayOfMonth(minimum.lengthOfMonth());
        return next.isAfter(LAST) ? LAST : next;
    }

    static Offer extended(Offer old, LocalDate end, LocalDate today) {
        if (end.isBefore(earliestEnd(old, today)) || end.isAfter(LAST))
            throw new IllegalArgumentException("Выберите более позднюю дату окончания");
        Offer result = old.copy();
        result.end = end.toString();
        return result;
    }
}
