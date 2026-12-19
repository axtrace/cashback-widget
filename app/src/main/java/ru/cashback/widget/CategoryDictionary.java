package ru.cashback.widget;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Подсказки для поля категории. Не определяет, за какие операции банк начислит кэшбэк. */
final class CategoryDictionary {
    private static final Pattern SPACES=Pattern.compile("[\\s\\p{Zs}]+");
    private static final Pattern DASH=Pattern.compile("[\u2010\u2011]");

    private static final String WORD="(?:[А-Яа-яЁё]+|[A-Za-z]+)";
    private static final Pattern PROPOSAL=Pattern.compile(WORD+"(?:[ -]"+WORD+"){0,5}");
    private static final Pattern PRIVATE_WORD=Pattern.compile(
            "[а-я]*банк[а-я]*|[a-z]*bank[a-z]*|сбер[а-я]*|sber[a-z]*|тинькофф|tinkoff|втб|vtb|псб|psb|мкб|mkb|отп|otp|"
            +"альфа|alfa|уралсиб|uralsib|озон|ozon|яндекс|yandex|вб|wb|вайлдберриз|wildberries|мтс|mts|рокет|rocket|"
            +"райффайзен|raiffeisen|совком|промсвязь|газпром|гпб|gpb|аскона|askona|ascona|пятерочка|"
            +"адрес|address|ул|улица|переулок|проспект|квартира|офис|тел|телефон|phone|mobile|почта|email|mailto|"
            +"telegram|whatsapp|никнейм|username|логин|login|пароль|password|паспорт|passport|инн|снилс|фио|"
            +"www|http|https|ftp|url|реквизиты|номер|account|card|карта|счет|бик|кпп|ип|"
            +"александр|александра|алексей|анастасия|андрей|анна|антон|артем|борис|валентина|василий|виктор|"
            +"виктория|владимир|галина|дарья|денис|дмитрий|евгений|екатерина|елена|иван|игорь|илья|ирина|константин|"
            +"максим|марк|марина|мария|михаил|наталья|николай|ольга|павел|петр|роман|светлана|семен|сергей|софья|татьяна|юлия|юрий|"
            +"иванов[а]?|петров[а]?|сидоров[а]?|смирнов[а]?|кузнецов[а]?|"
            +"alex|anna|david|jane|john|maria|mary|michael|peter|smith|[а-я]{2,}(?:ович|евич|овна|евна|инична)");
    private static final Pattern TITLE_CASE_SURNAME=Pattern.compile(
            "[А-ЯЁ][а-яё]{2,}(?:ов|ев|ёв|ин|ова|ева|ёва|ина|ский|ская|енко|ян|дзе|швили)");

    private static final String[][] NAMES={
            {"Все покупки", "На все покупки", "Любые покупки", "All purchases"},
            {"Все покупки на кассе"},
            {"Супермаркеты", "Супермаркет", "Supermarkets"},
            {"Продукты", "Продукты питания", "Groceries"},
            {"Супермаркеты и доставка продуктов"},
            {"Доставка продуктов", "Доставка продуктов питания"},
            {"Кафе и рестораны", "Рестораны и кафе", "Кафе, рестораны", "Кафе/рестораны"},
            {"Рестораны", "Ресторан", "Restaurants"},
            {"Кафе"},
            {"Общепит", "Общественное питание"},
            {"Фастфуд", "Фаст-фуд", "Fast food"},
            {"Доставка еды"},
            {"Кофейни", "Кофейня"},
            {"Транспорт"},
            {"Общественный транспорт"},
            {"Такси", "Taxi"},
            {"Каршеринг", "Carsharing"},
            {"АЗС", "Автозаправки", "Автозаправочные станции", "Заправки", "Gas stations"},
            {"Автоуслуги"},
            {"Автосервис", "Автосервисы"},
            {"Автотовары", "Товары для авто", "Товары для автомобиля"},
            {"Парковки", "Парковка", "Паркинг"},
            {"Аптеки", "Аптека", "Pharmacies"},
            {"Здоровье"},
            {"Медицина", "Медицинские услуги"},
            {"Стоматология", "Стоматологические услуги"},
            {"Красота"},
            {"Салоны красоты"},
            {"Косметика", "Косметические товары"},
            {"Косметика и парфюмерия", "Парфюмерия и косметика"},
            {"Спорт"},
            {"Спортивные услуги"},
            {"Спорттовары", "Товары для спорта", "Спортивные товары"},
            {"Фитнес", "Фитнес-клубы", "Фитнес клубы"},
            {"Животные"},
            {"Зоотовары", "Товары для животных", "Товары для питомцев"},
            {"Развлечения", "Entertainment"},
            {"Кино", "Кинотеатры", "Кинотеатр"},
            {"Театры", "Театр"},
            {"Концерты", "Концерт"},
            {"Книги", "Books"},
            {"Книжные магазины"},
            {"Путешествия", "Travel"},
            {"Авиабилеты", "Авиа-билеты"},
            {"Ж/д билеты", "ЖД билеты", "ЖД-билеты", "Железнодорожные билеты"},
            {"Отели", "Гостиницы", "Hotels"},
            {"Одежда"},
            {"Обувь"},
            {"Одежда и обувь", "Одежда/обувь", "Обувь и одежда"},
            {"Детские товары", "Товары для детей"},
            {"Электроника"},
            {"Бытовая техника"},
            {"Электроника и бытовая техника", "Бытовая техника и электроника"},
            {"Товары для дома", "Дом и быт"},
            {"Дом и сад", "Товары для дома и сада"},
            {"Строительство и ремонт", "Стройка и ремонт"},
            {"Цветы", "Цветочные магазины"},
            {"Образование", "Образовательные услуги"},
            {"Маркетплейсы", "Marketplace", "Marketplaces"},
            {"Онлайн-покупки", "Онлайн покупки", "Покупки онлайн", "Покупки в интернете"},
            {"Мобильная связь", "Сотовая связь"},
            {"ЖКХ", "Жилищно-коммунальные услуги", "Коммунальные платежи"}
    };

    // Каноническое имя вычисляется только по точному полному ключу.
    private static final Map<String,String> EXACT=new LinkedHashMap<>();
    private static final Map<String,List<String>> SEARCH_KEYS=new LinkedHashMap<>();
    static {
        for (String[] row:NAMES) {
            List<String> keys=new ArrayList<>(row.length);
            for (String name:row) {
                String key=key(name);
                String previous=EXACT.put(key,row[0]);
                if (previous!=null && !previous.equals(row[0])) throw new IllegalStateException("Дублируется категория: "+name);
                keys.add(key);
            }
            SEARCH_KEYS.put(row[0],keys);
        }
    }

    private CategoryDictionary() {}

    static String normalize(String typed) {
        if (typed==null) return "";
        String canonical=EXACT.get(key(typed));
        return canonical==null?typed:canonical;
    }

    static List<String> suggestions(String typed) {
        String query=key(typed);
        if (query.isEmpty()) return new ArrayList<>(SEARCH_KEYS.keySet());
        List<String> prefixes=new ArrayList<>();
        List<String> partial=new ArrayList<>();
        String exact=EXACT.get(query);
        for (Map.Entry<String,List<String>> entry:SEARCH_KEYS.entrySet()) {
            if (entry.getKey().equals(exact)) continue;
            if (contains(entry.getValue(),query,true)) prefixes.add(entry.getKey());
            else if (contains(entry.getValue(),query,false)) partial.add(entry.getKey());
        }
        if (exact!=null) prefixes.add(0,exact);
        prefixes.addAll(partial);
        return prefixes;
    }

    static boolean matches(String category,String query) {
        if (category==null) return false;
        String text=key(query);
        String label=key(category);
        if (label.contains(text)) return true;
        String canonical=EXACT.get(label);
        return canonical!=null && contains(SEARCH_KEYS.get(canonical),text,false);
    }

    private static boolean contains(List<String> labels,String query,boolean prefix) {
        for (String label:labels) if (prefix?label.startsWith(query):label.contains(query)) return true;
        return false;
    }

    private static String key(String typed) {
        if (typed==null) return "";
        String text=Normalizer.normalize(typed,Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replace('ё','е');
        return SPACES.matcher(DASH.matcher(text).replaceAll("-")).replaceAll(" ").trim();
    }

    static String proposalError(String name) {
        if (name==null || name.length()<3 || name.length()>48) return "Введите от 3 до 48 знаков.";
        if (!PROPOSAL.matcher(name).matches()) return "Используйте буквы, одиночные пробелы и дефисы.";
        if (EXACT.containsKey(key(name))) return "Это название уже есть в словаре.";
        String[] parts=name.split("[ -]");
        boolean titleCase=parts.length>=2;
        boolean surname=false;
        for (int i=0;i<parts.length;i++) {
            String part=parts[i];
            String word=key(part);
            titleCase &= Character.isUpperCase(part.charAt(0));
            surname |= TITLE_CASE_SURNAME.matcher(part).matches();
            if (PRIVATE_WORD.matcher(word).matches()
                    || (word.length()==1 && (i==0 || i==parts.length-1 || !"викосу".contains(word)))) {
                return "Проверьте название. Уберите имена, банки, контакты и реквизиты.";
            }
        }
        if (titleCase && surname) return "Проверьте, что название не содержит имя и фамилию.";
        return "";
    }

    static boolean isApprovedProposal(String name) { return proposalError(name).isEmpty(); }
}
