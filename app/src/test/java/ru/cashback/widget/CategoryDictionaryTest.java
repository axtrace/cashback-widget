package ru.cashback.widget;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CategoryDictionaryTest {
    private static int checked;

    public static void main(String[] args) {
        canonical("Все покупки","  ВСЁ\u00A0ПОКУПКИ  ");
        canonical("Все покупки","All purchases");
        canonical("Все покупки на кассе","ВСЁ ПОКУПКИ НА КАССЕ");
        canonical("Кафе и рестораны","Кафе\nи рестораны");
        canonical("Книги","BOOKS");
        canonical("АЗС","Автозаправочные станции");
        canonical("Фастфуд","Фаст\u2011фуд");
        canonical("Фитнес","фитнес клубы");
        canonical("Ж/д билеты","ЖД-билеты");
        canonical("Спорттовары","Спортивные товары");
        canonical("Зоотовары","Товары для питомцев");
        canonical("Электроника и бытовая техника","Бытовая техника и электроника");

        for (String original:Arrays.asList("Супермаркеты только по QR", "Супермаркет с 5%",
                "Все покупки на кассе магазина", "Все покупки онлайн", "Все покупки по карте", "Все остальное",
                "Аскона", "Аскона (мебель)", "Верный", "Яндекс Заправки", "Яндекс Еда", "S7 Airlines",
                "Аптеки и медицина", "Каршеринг + такси", "Кафе и рестораны по выходным",
                "Такси · Комфорт+", "Продукты (кроме алкоголя)", "Ozon Банк", "  Незнакомый текст \n")) {
            canonical(original,original);
        }
        canonical("Рестораны","Рестораны");
        canonical("Транспорт","Транспорт");
        canonical("Общественный транспорт","Общественный транспорт");
        canonical("Бытовая техника","Бытовая техника");
        canonical("Животные","Животные");
        canonical("Продукты","Продукты");
        canonical("Здоровье","Здоровье");
        canonical("",null);

        check(CategoryDictionary.matches("Супермаркеты","ПЕРМАРК"),"Внутренняя часть названия");
        check(CategoryDictionary.matches("Супермаркеты","supermark"),"Часть синонима");
        check(CategoryDictionary.matches("Товары для питомцев","зоотов"),"Поиск по синониму сохранённого названия");
        check(CategoryDictionary.matches("Все покупки","всё пок"),"Е и ё в поиске");
        check(CategoryDictionary.matches("Все покупки","все\u0308 пок"),"Комбинируемая форма ё");
        check(CategoryDictionary.matches("Верный","веРН"),"Прямой поиск неизвестного названия");
        check(!CategoryDictionary.matches("Все покупки","на кассе"),"Универсальная ставка не совпадает с условием");
        check(CategoryDictionary.matches("Все покупки на кассе","на кассе"),"Ищется точное условие в названии");
        check(!CategoryDictionary.matches("Яндекс Заправки","АЗС"),"Продавец не становится общей категорией");
        check(!CategoryDictionary.matches("Продукты","supermarket"),"Супермаркеты отдельно от продуктов");
        check(!CategoryDictionary.matches("ОТДЫХ", "спорт"),"Посторонний запрос");
        check(!CategoryDictionary.matches(null,""),"Нет категории");
        check(CategoryDictionary.matches("Новая категория",null),"Пустой поиск не скрывает категории");

        List<String> all=CategoryDictionary.suggestions(null);
        Set<String> unique=new HashSet<>(all);
        check(all.size()>=50 && unique.size()==all.size(),"Список без повторений");
        check("Супермаркеты".equals(CategoryDictionary.suggestions("супермаркет").get(0)),"Точное совпадение раньше продолжений");
        check(CategoryDictionary.suggestions("газ stations").isEmpty(),"Выдуманный синоним отсутствует");
        check(CategoryDictionary.suggestions("коф").get(0).equals("Кофейни"),"Начало названия");
        check(CategoryDictionary.suggestions("superm").contains("Супермаркеты"),"Подсказка по синониму");
        check(CategoryDictionary.suggestions("всё покупки").get(0).equals("Все покупки"),"Е и ё в подсказках");
        check(CategoryDictionary.suggestions("покупки на кассе").equals(Arrays.asList("Все покупки на кассе")),"Отдельная подсказка для покупок на кассе");

        String longest="Мастерские по настройке музыкальных инструментов";
        check(longest.length()==48,"Граница допустимой длины для проверки");
        for (String name:Arrays.asList("SPA", longest, "Ателье", "Прачечные", "ХИМЧИСТКИ", "Магазин ковров",
                "Билеты в музеи", "Товары для бега", "Спортивно-оздоровительные центры", "Fitness classes",
                "Пробные уроки рисования", "Туристические походы в дальние страны", "Интеллектуальные игры")) {
            check(CategoryDictionary.isApprovedProposal(name),"Новое имя разрешено: "+name);
            check(CategoryDictionary.proposalError(name).isEmpty(),"Корректное название без сообщения об ошибке");
        }
        for (String disallowed:Arrays.asList(null,"", "SP", longest+"ы", "Т-Банк", "Сбербанк", "Озон Банк", "Аскона",
                "Sber", "SBER", "Магазины Sber", "Sber-Prime", "SberPay", "SberBank", "SВER", "S B E R",
                "Иван Иванов", "Анна", "улица Ленина", "test@example.org", "+79001234567",
                "2200 1234 5678 9012", "Аптеки 5%", "Аптеки", "Химчистки 5%", "Химчистки\nИван",
                "Химчистки\u200b", " Химчистки ", "Химчистки&body=данные", "Химчистки#данные",
                "Товары для  детей", "Всё — покупки", "<b>Химчистки</b>", "[Текст](https://example.org)",
                "@нейм", "www example org", "Товары Паспорт", "Реквизиты Плательщика", "Пётр Петрович",
                "роман юрьевич", "Борей Шувалов", "Фамилия Иванова", "John Doe", "И И С", "АА",
                "Кружки для рисования и лепки для детей", "Оченьдлинноеназваниебольшесорокавосьмисимволовсдобавкой",
                "Комната ١٢٣", "Пoчта", "Химчистки\tВещей", "Химчистки\r", "Химчистки\u0000", "Прокат\u00a0вещей",
                "\u202eХимчистки", "Вещи 🍀", "Road 🚲 driving")) {
            check(!CategoryDictionary.isApprovedProposal(disallowed),"Недопустимое название отклонено: "+disallowed);
        }
        System.out.println("CategoryDictionaryTest: "+checked+" checks OK ("+all.size()+" categories)");
    }

    private static void canonical(String expected,String typed) {
        check(expected.equals(CategoryDictionary.normalize(typed)),"Нормализация: "+typed);
    }

    private static void check(boolean passed,String description) {
        if (!passed) throw new AssertionError(description);
        checked++;
    }
}
