package ru.cashback.widget;

import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;

/** Только проверенные предложения. Пустая граница означает отсутствие сведений. */
final class Book {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    static String key(String s) {
        return s.trim().replaceAll("[\\s\\p{Zs}]+", " ").toLowerCase(Locale.ROOT).replace('ё','е');
    }

    static String iso(String date) {
        return iso(date,LocalDate.now());
    }

    static String iso(String date,LocalDate today) {
        if (date.matches("[0-9]{1,2}[./][0-9]{1,2}")) {
            String[] parts=date.split("[./]");
            date=String.format(Locale.ROOT,"%02d.%02d.%04d",Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),today.getYear());
        }
        if (date.isEmpty()) return "";
        try {
            LocalDate d = date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") ?
                    LocalDate.parse(date) : LocalDate.parse(date, DATE);
            if (d.getYear() > 0 && d.getYear() <= 9999) return d.toString();
        } catch (java.time.DateTimeException ignored) {}
        throw new IllegalArgumentException("Проверьте дату. Формат ДД.ММ.ГГГГ");
    }

    static String show(String date) {
        return date.isEmpty() ? "" : DATE.format(LocalDate.parse(date));
    }

    static Offer validated(Offer input) {
        return checked(input, false);
    }

    static Offer checked(Offer input, boolean draft) {
        Offer o = input.copy();
        o.bank = o.bank.trim();
        o.card = o.card.trim();
        o.category = o.category.trim();
        o.condition = o.condition.trim();
        if (o.bank.isEmpty() || o.category.isEmpty())
            throw new IllegalArgumentException("Укажите банк и категорию");
        if (o.rate.trim().isEmpty() && !o.rateWarning.isEmpty() && draft) {
            o.rate = "";
        } else {
            String rate = o.rate.trim().replaceFirst("\\s*%$", "").replace(',', '.');
            if (!rate.matches("[0-9]{1,3}(\\.[0-9]{1,3})?"))
                throw new IllegalArgumentException("Введите процент, например 5 или 2,5");
            BigDecimal value = new BigDecimal(rate);
            if (value.signum() <= 0 || value.compareTo(BigDecimal.valueOf(100)) > 0)
                throw new IllegalArgumentException("Процент должен быть больше 0 и не выше 100");
            o.rate = value.stripTrailingZeros().toPlainString();
            o.rateWarning = "";
        }
        o.start = iso(o.start.trim());
        o.end = iso(o.end.trim());
        if (before(o.end, o.start)) throw new IllegalArgumentException("Конец срока раньше начала");
        return o;
    }

    static boolean before(String a, String b) {
        return !a.isEmpty() && !b.isEmpty() && a.compareTo(b) < 0;
    }

    static boolean active(Offer o, LocalDate today) {
        return !before(o.end, today.toString()) && !before(today.toString(), o.start);
    }

    static String period(Offer o) {
        return (o.start.isEmpty() ? "" : "с " + show(o.start) + " ") +
                (o.end.isEmpty() ? "срок неизвестен" : "по " + show(o.end));
    }

    static String account(Offer o) {
        return o.bank + " · " + (o.card.isEmpty() ? "карта не указана" : o.card);
    }

    static String percent(Offer o) { return o.rate.replace('.', ',') + "%"; }

    private static String effectiveKind(Offer o) {
        return "Категория".equals(o.kind) && merchant(o.category) ? "Партнёр" : o.kind;
    }

    static String name(Offer o) {
        String kind=effectiveKind(o);
        return "Категория".equals(kind) ? o.category : kind + " · " + o.category;
    }

    static String describe(Offer o) {
        return name(o) + "   " + percent(o) + "\n" + account(o) + "\n" + period(o)
                + (o.condition.isEmpty() ? "" : "\n" + o.condition);
    }

    enum Match { DISTINCT, IDENTICAL, CHECK }
    static Match compare(Offer a, Offer b) {
        if (!effectiveKind(a).equals(effectiveKind(b)) || !key(a.category).equals(key(b.category)) || !key(a.bank).equals(key(b.bank))
                || before(a.end,b.start) || before(b.end,a.start)) return Match.DISTINCT;
        if (!key(a.card).equals(key(b.card)))
            return a.card.isEmpty() || b.card.isEmpty() ? Match.CHECK : Match.DISTINCT;
        // Без номера карты объединяем только точные повторы из одной распознанной программы.
        boolean sameProgram=!a.program.isEmpty() && a.program.equals(b.program) && !a.bank.isEmpty();
        if ((!a.card.isEmpty() || sameProgram) && key(a.condition).equals(key(b.condition))
                && a.rate.equals(b.rate) && a.start.equals(b.start) && a.end.equals(b.end))
            return Match.IDENTICAL;
        return Match.CHECK;
    }

    /** Проверяем весь список до показа конфликтов, чтобы повторный импорт был идемпотентен. */
    static List<Offer> clashes(List<Offer> saved, Offer next) {
        List<Offer> result = new ArrayList<>();
        for (Offer o : saved) {
            Match m = compare(o, next);
            if (m == Match.IDENTICAL) return null;
            if (m == Match.CHECK) result.add(o);
        }
        return result;
    }

    static final class Group {
        final String name;
        final List<Offer> offers = new ArrayList<>();
        Group(String name) { this.name = name; }
    }

    enum Order {
        GENERAL("Сначала общее"), RATE("По проценту"), ALPHA("По алфавиту");
        final String title;
        Order(String title) { this.title=title; }
        static Order read(String name) {
            for (Order o:values()) if (o.name().equals(name)) return o;
            return GENERAL;
        }
    }

    private static final java.util.regex.Pattern MERCHANT=java.util.regex.Pattern.compile(
            "(?:в )?(?:аскон[аеы]|askona|ascona)(?:\\.ru)?");
    private static final java.util.regex.Pattern UNIVERSAL = java.util.regex.Pattern.compile(
            "(?:(?:к[еэ]шб[еэ]к )?(?:(?:на|за) )?(?:(?:все|любые) (?:покупки|категории|товары|траты|расходы|оплаты)(?: по карте)?|все|все остальное)|во всех категориях|за любую покупку|на любую покупку|все остальное|all purchases|everything)");
    static boolean merchant(String title) {
        return MERCHANT.matcher(key(title).replaceAll("[«»\"“”]","")).matches();
    }
    private static int tier(Offer o) {
        if (!"Категория".equals(o.kind) || merchant(o.category)) return 2;
        String label=key(o.category).replaceAll("[.!]+$","");
        return UNIVERSAL.matcher(label).matches() || label.equals("все покупки на кассе") ? 0 : 1;
    }
    private static int byRate(Offer a,Offer b) {
        return new BigDecimal(b.rate.replace(',','.')).compareTo(new BigDecimal(a.rate.replace(',','.')));
    }
    private static int categoryOrder(Offer a,Offer b,Order order,Collator ru) {
        if (order==Order.GENERAL) {
            int rank=Integer.compare(tier(a),tier(b));
            if (rank!=0) return rank;
        }
        if (order!=Order.ALPHA) {
            int rate=byRate(a,b);
            if (rate!=0) return rate;
        }
        int title=ru.compare(a.category.trim(),b.category.trim());
        return title!=0 ? title : byRate(a,b);
    }

    static List<Group> groups(List<Offer> saved, boolean banks, LocalDate day) {
        return groups(saved,banks,day,Order.GENERAL);
    }

    static List<Group> groups(List<Offer> saved, boolean banks, LocalDate day,Order order) {
        Map<String,Group> map = new LinkedHashMap<>();
        for (Offer o : saved) {
            if (!active(o, day)) continue;
            String name = banks ? o.bank : name(o);
            map.computeIfAbsent(key(name), k -> new Group(name)).offers.add(o);
        }
        List<Group> list = new ArrayList<>(map.values());
        Collator ru = Collator.getInstance(new Locale("ru"));
        ru.setStrength(Collator.SECONDARY);
        // Вначале находим лучшую ставку внутри каждой категории, затем упорядочиваем группы.
        for (Group group : list) group.offers.sort((a,b) -> {
            int rank=banks ? categoryOrder(a,b,order,ru) : byRate(a,b);
            if (rank!=0) return rank;
            int byTerms=Boolean.compare(!a.condition.isEmpty(),!b.condition.isEmpty());
            return byTerms!=0 ? byTerms : ru.compare(account(a),account(b));
        });
        list.sort((a,b)->banks ? ru.compare(a.name,b.name)
                : categoryOrder(a.offers.get(0),b.offers.get(0),order,ru));
        return list;
    }

    static String visible(String value) {
        List<String> pieces = new ArrayList<>();
        for (String part : value.split("[·|]")) {
            String normalized=key(part);
            if (normalized.isEmpty() || normalized.matches("(?:карта|срок|дата|год)? *(?:не указан[ао]?|неизвест[а-я]*|нет данных|уточните год|[—–-])")) continue;
            pieces.add(part.trim());
        }
        return String.join(" · ",pieces);
    }

    private static String shortDate(LocalDate date, LocalDate today) {
        return date.getYear()==today.getYear() ? show(date.toString()).substring(0,5) : show(date.toString());
    }

    static String compactPeriod(Offer o,LocalDate today) {
        LocalDate from=o.start.isEmpty()?null:LocalDate.parse(o.start);
        LocalDate to=o.end.isEmpty()?null:LocalDate.parse(o.end);
        if (from==null) return to==null?"":"по "+shortDate(to,today);
        if (to==null) return "с "+shortDate(from,today);
        if (from.equals(to)) return shortDate(to,today);
        if (from.getDayOfMonth()==1 && from.plusMonths(1).minusDays(1).equals(to)) {
            String[] months={"янв.","февр.","март","апр.","май","июнь","июль","авг.","сент.","окт.","нояб.","дек."};
            return months[from.getMonthValue()-1]+" "+from.getYear();
        }
        return shortDate(from,today)+"–"+shortDate(to,today);
    }

    static final class Row {
        final String group, title, detail, rate, heading, bank, card;
        Row(Group g,Offer o,boolean banks,boolean first,LocalDate today) {
            group=g.name;
            heading=banks && first ? g.name : "";
            title=name(o);
            bank=o.bank;
            card=visible(o.card);
            List<String> info=new ArrayList<>();
            if (!card.isEmpty() && !key(card).equals(key(bank))) info.add(card);
            String period=compactPeriod(o,today);
            if (!period.isEmpty()) info.add(period);
            String terms=visible(o.condition);
            if (!terms.isEmpty()) info.add(terms);
            detail=String.join(" · ",info);
            rate=percent(o);
        }
    }

    static List<Row> rows(List<Offer> saved,boolean banks,LocalDate date) {
        return rows(saved,banks,date,"");
    }

    static List<Row> rows(List<Offer> saved,boolean banks,LocalDate date,String selected) {
        return rows(saved,banks,date,selected,Order.GENERAL);
    }

    static List<Row> rows(List<Offer> saved,boolean banks,LocalDate date,String selected,Order order) {
        return rows(saved,banks,date,selected,order,"");
    }

    static List<Row> rows(List<Offer> saved,boolean banks,LocalDate date,String selected,Order order,String query) {
        List<Offer> filtered=new ArrayList<>();
        for (Offer o:saved) if ((selected.isEmpty() || key(o.bank).equals(key(selected)))
                && (query.isEmpty() || CategoryDictionary.matches(o.category,query))) filtered.add(o);
        List<Row> rows=new ArrayList<>();
        for (Group g:groups(filtered,banks,date,order)) {
            for (int i=0;i<(banks?g.offers.size():1);i++) {
                rows.add(new Row(g,g.offers.get(i),banks,i==0 && selected.isEmpty(),date));
            }
        }
        return rows;
    }
}
