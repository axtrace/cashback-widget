package ru.cashback.widget;

import java.time.LocalDate;
import java.util.List;

public final class ImportTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 20);
    private static int checks;

    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
        checks++;
    }

    private static List<Offer> read(String text) {
        return Parser.parse(text, DATE);
    }

    private static void rate(String input, String expected) {
        check(expected.equals(Parser.columnRate(input)), "Колонка " + input);
        for (String line : new String[]{input + " Кино", "Кино " + input}) {
            List<Offer> offers = read(line);
            check(expected.isEmpty() ? offers.isEmpty() :
                    offers.size() == 1 && offers.get(0).rate.equals(expected), line);
        }
    }

    public static void main(String[] args) {
        rate("1,025%", "1.025");
        rate("0,005%", "0.005");
        rate("0.001%", "0.001");
        rate("5,50 %", "5.5");
        rate("100.000%", "100");
        for (String bad : new String[]{"-7%", "−7%", "+7%", "0%", "100,001%", "1005%", "1,0025%",
                "1, 025%", "1–5%", "1/5%", "5% 7%", "5% или 7%", "5% 5%", "3%%"}) rate(bad, "");
        for (String command : new String[]{"Активировать", "Условия", "Получить", "Подробнее", "Активировать сейчас"}) {
            check(Parser.service(command), "Служебное название колонки " + command);
            check(read("5% " + command).isEmpty(), "Перед командой " + command);
            check(read(command + " 20%").isEmpty(), "После команды " + command);
            check(read("50%\n" + command).isEmpty(), "Две строки " + command);
        }
        check(read("5% Активировать\n20% Условия\n50% Получить\nАптеки 5%").size()==1, "Команды и категория");
        check(read("Кино — 5 %").get(0).rate.equals("5"), "Тире между названием и ставкой");
        check(read("АЗС до 7,5%").get(0).condition.equals("до 7.5%"), "Предел ставки");
        check(!Parser.payHeader("Платите через Яндекс Пэй"), "Рекламное упоминание");
        check(!Parser.payHeader("Яндекс Пэй"), "Название сервиса без программы");
        check(Parser.payHeader("СВОиПЛЮСы"), "Заголовок без пробела");
        check(Parser.payHeader("CBOM ПЛЮСЫ"), "Буквы разного алфавита");
        check(Parser.headerMonth("Возврат баллов в феврале",DATE).end.isEmpty(), "Месяц возврата");
        check(Parser.headerMonth("Платите через Яндекс Пэй в апреле",DATE).start.isEmpty(), "Месяц рекламы");
        check(Parser.headerMonth("Возврат баллов в феврале\nКатегории в декабре",DATE).end.equals("2026-12-31"),
                "Месяц из заголовка");
        check(Parser.headerMonth("Свои плюсы в феврале 2028",DATE).end.equals("2028-02-29"), "Явный год");
        check(Parser.headerMonth("Категории в декабре\nКатегории в январе",DATE).start.isEmpty(), "Два периода");
        check("Карта Пэй".equals(Parser.columnCard("Свои плюсы\nКарта Пэй\nКино 5%")), "Именная карта");
        check("Мир •• 1234".equals(Parser.columnCard("Карта: Мир •• 1234\nКино 5%")), "Явная карта");
        check("Black и Платинум".equals(Parser.columnCard("Кэшбэк по картам Black и Платинум")), "Общий заголовок");
        String two="Карта: Мир •• 1234\nКино 5%\nКарта: Мир •• 5678\nКино 5%";
        check(Parser.columnCard(two)==null,"Две разные карты");
        List<Offer> rows=read(two);
        check(rows.size()==2 && "Мир •• 1234".equals(rows.get(0).card)
                && "Мир •• 5678".equals(rows.get(1).card), "Сохранены обе привязки");
        check(Book.compare(rows.get(0),rows.get(1))==Book.Match.DISTINCT,"Разные карты не объединяются");
        System.out.println("ImportTest OK, проверок " + checks);
    }
}
