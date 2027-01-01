package ru.cashback.widget;

import java.time.LocalDate;
import java.util.List;

public final class ParserTest {
    private static int checks;
    private static List<Offer> read(String raw) {
        return Parser.parse(raw, LocalDate.of(2026, 12, 19));
    }
    private static void eq(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual))
            throw new AssertionError("Проверка " + checks + " • ожидалось " + expected + ", получено " + actual);
    }

    public static void main(String[] args) {
        eq(true,Parser.continuation("в Городе"));
        eq(true,Parser.continuation("бытовая техника"));
        for (String line:new String[]{"получить","в январе","в приложении","только по карте","5% Кино","условия"})
            eq(false,Parser.continuation(line));
        List<Offer> a = read("Банк: Север\nКарта: Мир •• 1234\nКэшбэк на декабрь 2026\n"
                + "Супермаркеты — 5 %\n7,50% Аптеки\nТранспорт\n3%\n2,5 %\nКино");
        eq(4, a.size());
        eq("Север", a.get(0).bank);
        eq("Мир •• 1234", a.get(0).card);
        eq("Супермаркеты", a.get(0).category);
        eq("5", a.get(0).rate);
        eq("7.5", a.get(1).rate);
        eq("Аптеки", a.get(1).category);
        eq("Транспорт", a.get(2).category);
        eq("Кино", a.get(3).category);
        eq("2026-12-01", a.get(3).start);
        eq("2026-12-31", a.get(3).end);
        a = read("Банк Восток\nКарта *1234\nс 20.12.2026 по 05.01.2027\n"
                + "АЗС до 10% при оплате по QR\nЛимит 200 ₽\nКарта *2345\nАЗС 2%\nВТБ\nАЗС 3%");
        eq(3, a.size());
        eq("Банк Восток", a.get(0).bank);
        eq("*1234", a.get(0).card);
        eq("до 10% · при оплате по QR · Лимит 200 ₽", a.get(0).condition);
        eq("*2345", a.get(1).card);
        eq("", a.get(1).condition);
        eq("2026-12-20", a.get(0).start);
        eq("2027-01-05", a.get(0).end);
        eq("", a.get(1).end);
        eq("ВТБ", a.get(2).bank);
        eq("", a.get(2).card);
        eq("", a.get(2).end);
        a = read("5 % на Супермаркеты до 15 января 2027\nКафе 4% до 31.02.2027\n"
                + "Авто 8% до 15 января\nЦветы 3% с 1 по 20 декабря 2026\nАптеки 6%\nПо 20.01.2027");
        eq(5, a.size());
        eq("Супермаркеты", a.get(0).category);
        eq("2027-01-15", a.get(0).end);
        eq("", a.get(1).end);
        eq("до 31.02.2027", a.get(1).condition);
        eq("", a.get(2).condition);
        eq("2026-01-15", a.get(2).end);
        eq("2026-12-01", a.get(3).start);
        eq("2026-12-20", a.get(3).end);
        eq("2027-01-20", a.get(4).end);
        a = read("Кэшбэк на февраль 2028\nБанк: Восток\nДебетовая карта Мир\nТолько по подписке\n"
                + "Гостиницы 8 %\nКредитная карта Мир\nГостиницы 4 %");
        eq(2, a.size());
        eq("Дебетовая карта Мир", a.get(0).card);
        eq("Только по подписке", a.get(0).condition);
        eq("Кредитная карта Мир", a.get(1).card);
        eq("", a.get(1).condition);
        eq("2028-02-29", a.get(1).end);
        eq(0, read("Кэшбэк до 10%\nКино 5% или 8%\nТакси 120%\nКафе 0%\n500 ₽\n11%").size());
        eq(0, read(null).size());
        eq("", read("Супермаркеты 5%").get(0).bank);
        LocalDate anchor=LocalDate.of(2032,12,30);
        eq("2032-02-29",Parser.headerMonth("Повышенный кэшбэк в феврале",anchor).end);
        eq("2028-02-29",Parser.headerMonth("Выгода в феврале 2028",anchor).end);
        eq("",Parser.headerMonth("Скидка без даты",anchor).end);
        eq("2032-12-01",Parser.parse("Категории в декабре\nТакси 3%",anchor).get(0).start);
        eq("2032-11-30",Parser.parse("Кэшбэк на ноябрь\nТакси 3%",anchor).get(0).end);
        eq("2032-08-03",Parser.parse("Такси 3% до 3.08",anchor).get(0).end);
        eq("2032-08-03",Parser.parse("Такси 3% до 3 августа",anchor).get(0).end);
        eq("2034-08-03",Parser.parse("Такси 3% до 3 августа 2034",anchor).get(0).end);
        eq("2032-09-10",Parser.parse("Такси 3% с 1 по 10 сентября",anchor).get(0).end);
        eq("2032-02-01",Parser.parse("Такси 3% с 1.02 по 10.02",anchor).get(0).start);
        eq("",Parser.parse("Такси 3% с 1.02 по 30.02",anchor).get(0).end);
        eq("",Parser.parse("Такси 3%",anchor).get(0).end);
        System.out.println("ParserTest OK, проверок " + checks);
    }
}
