package ru.cashback.widget;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class OfferDatesTest {
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    private static Offer offer(String start, String end) {
        Offer o = new Offer();
        o.start = start;
        o.end = end;
        return o;
    }

    private static void suggestion(String end, String today, String expected) {
        LocalDate date = LocalDate.parse(today);
        Offer old = offer("", end);
        LocalDate newEnd = OfferDates.suggestedEnd(old, date);
        Offer copy = OfferDates.extended(old, newEnd, date);
        check(copy.end.equals(expected) && old.end.equals(end), end + " → " + expected);
    }

    private static void invalid(Runnable r, String label) {
        try {
            r.run();
            throw new AssertionError(label);
        } catch (IllegalArgumentException expected) { checks++; }
    }

    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026, 12, 20);
        Offer past = offer("", "2026-12-19");
        Offer last = offer("", "2026-12-20");
        Offer future = offer("2027-01-01", "2027-01-31");
        Offer open = offer("", "");
        Offer scheduled = offer("2027-02-01", "");
        Offer earlier = offer("2020-02-01", "2020-02-29");
        check(OfferDates.expired(past, day), "Вчера истекло");
        check(!OfferDates.expired(last, day), "Последний день включён");
        check(OfferDates.expired(last, day.plusDays(1)), "После полуночи");
        check(!OfferDates.expired(future, day), "Преждевременное удаление");
        check(!OfferDates.expired(open, day.plusYears(20)), "Неизвестный срок");
        check(!OfferDates.expired(scheduled, day), "Будущее предложение без даты окончания");
        List<Offer> all = Arrays.asList(past, last, future, open, scheduled, earlier);
        List<Offer> expired = OfferDates.expired(all, day);
        check(expired.equals(Arrays.asList(past, earlier)), "Только истёкшие с сохранением порядка");
        check(OfferDates.expiredCount(all, day) == 2, "Счётчик истёкших");
        check(OfferDates.remaining(all, day).equals(Arrays.asList(last, future, open, scheduled)), "Сохраняются будущие и бессрочные");
        expired.clear();
        check(all.size() == 6, "Отдельный список для удаления");
        check(OfferDates.expired(Collections.emptyList(), day).isEmpty(), "Пустой список");
        suggestion("2026-12-31", "2026-12-20", "2027-01-31");
        suggestion("2027-01-31", "2027-01-31", "2027-02-28");
        suggestion("2028-01-31", "2028-01-23", "2028-02-29");
        suggestion("2028-02-29", "2028-02-29", "2028-03-31");
        suggestion("2027-02-28", "2027-02-28", "2027-03-31");
        suggestion("2028-02-28", "2028-02-28", "2028-03-28");
        suggestion("2027-04-30", "2027-04-20", "2027-05-31");
        suggestion("2027-01-30", "2027-01-10", "2027-02-28");
        suggestion("2027-12-12", "2027-12-01", "2028-01-12");
        suggestion("2020-01-15", "2026-12-20", "2026-12-31");
        suggestion("2020-01-15", "2028-02-20", "2028-02-29");
        suggestion("", "2026-12-20", "2026-12-31");
        check(OfferDates.suggestedEnd(scheduled, day).equals(LocalDate.of(2027, 2, 28)), "После будущего начала");
        invalid(() -> OfferDates.extended(scheduled, day, day), "Раньше начала");
        invalid(() -> OfferDates.extended(last, day, day), "Дата не продлевает срок");
        invalid(() -> OfferDates.extended(earlier, day.minusDays(1), day), "Снова истечёт в прошлом");
        invalid(() -> OfferDates.suggestedEnd(offer("", "9999-12-31"), day), "Граница формата");
        suggestion("9999-12-01", "2026-12-20", "9999-12-31");
        earlier.category = "Аптеки";
        earlier.bank = "Север";
        earlier.card = "Мир";
        earlier.rate = "7.5";
        earlier.condition = "Онлайн";
        Offer changed = OfferDates.extended(earlier, day, day);
        check(changed != earlier && earlier.end.equals("2020-02-29") && changed.end.equals(day.toString())
                && changed.start.equals(earlier.start) && changed.category.equals(earlier.category)
                && changed.bank.equals(earlier.bank) && changed.card.equals(earlier.card)
                && changed.rate.equals(earlier.rate) && changed.condition.equals(earlier.condition)
                && changed.kind.equals(earlier.kind), "Меняем только срок в копии");
        System.out.println("Сроки предложений: " + checks + " проверок пройдено");
    }
}
