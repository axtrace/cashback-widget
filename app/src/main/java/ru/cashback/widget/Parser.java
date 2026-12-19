package ru.cashback.widget;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Один вызов на снимок. Результат всегда требует проверки перед сохранением. */
public final class Parser {
    private Parser() {}

    private static Pattern re(String s) {
        return Pattern.compile(s, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static final Pattern RATE = re("(?<![\\d.,+−–—/\\-])(до |от )?(\\d{1,3}(?:[.,]\\d{1,3})?) *%");
    private static final Pattern SERVICE = re("^(?:получить|активировать|условия|копится до|акция до|"
            + "подробнее|подключить|платите через|возврат баллов)\\b.*");
    private static final Pattern BANK = re("^(?:банк *[:—-]? +.{1,55}|банк: *.{1,55}|"
            + "[\\p{L} .-]{1,40}банк|сбер|втб|тинькофф|райффайзен|альфа|озон банк|мтс банк)$");
    private static final Pattern CARD = re("^(?:карта\\b *[:—-]? *(.{1,60})"
            + "|((?:дебетовая|кредитная) карта\\b.{0,60}|.{0,35}[•*·]{1,6} *\\d{4}))$");
    private static final Pattern HEADER = re("^(?:мой |ваш |повышенный |выбранные |любимые )?"
            + "(?:к[эе]шб[эе]к[а]?|категории|выберите|бонусы|подробнее|готово|все категории|выбрано)\\b.*");
    private static final Pattern TERMS = re("(?:^| +)(?:при |только\\b|не более|лимит|кроме |от \\d|"
            + "действу(?:ет|ют) до|по QR|без подписки|с подпиской|сумма покупки|в месяц|"
            + "до \\d|по \\d|максимум|с \\d|в приложении|онлайн\\b|за покупки|по карте|по подписке|по выходным|\\()");
    private static final String[] MONTHS = {
        "январ", "феврал", "март", "апрел", "ма", "июн", "июл", "август", "сентябр", "октябр", "ноябр", "декабр"
    };
    private static final String MONTH = "(?:январ[ьяе]|феврал[ьяе]|март[ае]?|апрел[ьяе]|ма[йяе]|июн[ьяе]|июл[ьяе]|"
            + "август[ае]?|сентябр[ьяе]|октябр[ьяе]|ноябр[ьяе]|декабр[ьяе])";
    private static final String DATE = "(\\d{1,2})(?:[./](\\d{1,2})| ("+MONTH+"))(?:[./ ](\\d{4}))?(?!\\d|[./]\\d| +\\d{2,4}\\b(?! *%))";
    private static final Pattern RANGE = re("(?:^| )(?:с +)?(?:(?:" + DATE + ")|(\\d{1,2})) *(?:по|до|[-–—]) *"
            + DATE);
    private static final Pattern UNTIL = re("(?:^| )(до|по|с|срок действия:?|действует до|действуют до|действует по|действуют по) +"
            + DATE);
    private static final Pattern PERIOD = re("^(?:(?:категории|к[эе]шб[эе]к|категории к[эе]шб[эе]ка|выгода|повышенный к[эе]шб[эе]к) )?"
            + "(?:на |за |в )?(" + MONTH + ")(?: (\\d{4}))?(?: г\\.?)?$");
    private static final Pattern MONTH_IN_HEADER = re("\\b(?:категории|к[эе]шб[эе]к[а]?|выгода|свои *плюсы)"
            + " +(?:в|на|за) +("+MONTH+")(?: +(\\d{4}))?(?= |$|[.,!])");
    private static final Pattern LEGACY = re("(?:^| · )(В "+MONTH+") · уточните год$");

    static String sharedCards(String text) {
        if (re("\\bпо\\s+картам[ :\\s]+(?:black|бл[эе]к)\\s+и\\s+(?:платинум|platinum)\\b").matcher(text).find()) return "Black и Платинум";
        Matcher m=re("(?:к[эе]шб[эе]к +)?по +картам[ :]+([a-zа-яё0-9 -]{2,36} +и +[a-zа-яё0-9 -]{2,36})(?= *[\\n\\r]|$)").matcher(text);
        if (!m.find()) return "";
        String names=m.group(1).trim().replaceAll(" +"," ");
        return blackPlatinum(names)?"Black и Платинум":names;
    }
    static boolean blackPlatinum(String s) {
        return Book.key(s).matches("(?:black|бл[эе]к) и (?:платинум|platinum)");
    }

    static boolean payHeader(String text) {
        // Латинские буквы и М вместо И встречаются в заголовках при смешанном OCR.
        return re("(?<!\\p{L})[сc][вb][оo][иимmn] *плюс[ыь]?(?!\\p{L})").matcher(Book.key(text)).find();
    }

    private static String cardName(Matcher card) {
        String name=card.group(1)!=null?card.group(1):card.group(2);
        return Book.key(name).equals("пэй")?"Карта Пэй":name;
    }

    // null означает разные карты на одном снимке. Тогда используем построчный разбор.
    static String columnCard(String text) {
        String found=sharedCards(text);
        for (String line:text.split("[\\r\\n\\f]+")) {
            if (line.contains("%")) continue;
            Matcher card=CARD.matcher(line.trim().replaceAll("[\\p{Zs}\\t]+"," "));
            if (!card.matches()) continue;
            String name=cardName(card);
            if (!found.isEmpty() && !Book.key(found).equals(Book.key(name))) return null;
            found=name;
        }
        return found;
    }

    static boolean service(String label) {
        return SERVICE.matcher(clean(label)).matches();
    }

    private static String rateValue(Matcher rate) {
        BigDecimal value=new BigDecimal(rate.group(2).replace(',','.'));
        if (value.signum()<=0 || value.compareTo(BigDecimal.valueOf(100))>0) return "";
        return value.stripTrailingZeros().toPlainString();
    }

    /** В правой колонке уже отделены название и значок. Принимаем число только целиком. */
    static String columnRate(String text) {
        Matcher m=RATE.matcher(text.replaceAll("[\\p{Zs}\\t]+"," ").trim());
        return m.matches() && m.group(1)==null?rateValue(m):"";
    }

    private static int month(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (int i = 0; i < MONTHS.length; i++) {
            if (lower.startsWith(MONTHS[i])) return i + 1;
        }
        throw new DateTimeException("Неизвестный месяц");
    }

    private static LocalDate date(Matcher m, int i, LocalDate today) {
        return LocalDate.of(m.group(i+3)==null ? today.getYear() : Integer.parseInt(m.group(i+3)),
                m.group(i+1)==null ? month(m.group(i+2)) : Integer.parseInt(m.group(i+1)),
                Integer.parseInt(m.group(i)));
    }

    private static void setMonth(Offer o, Matcher m, LocalDate today) {
        YearMonth ym=YearMonth.of(m.group(2)==null ? today.getYear() : Integer.parseInt(m.group(2)),month(m.group(1)));
        o.start=ym.atDay(1).toString();
        o.end=ym.atEndOfMonth().toString();
    }

    static Offer headerMonth(String text, LocalDate today) {
        Offer result=new Offer();
        for (String line:text.split("[\\r\\n\\f]+")) {
            String label=line.trim().replaceAll("[\\p{Zs}\\t]+"," ");
            if (service(label)) continue;
            Matcher m=PERIOD.matcher(label);
            if (!m.matches()) {
                m=MONTH_IN_HEADER.matcher(label);
                if (!m.find()) continue;
            }
            Offer period=new Offer();
            setMonth(period,m,today);
            if (!result.start.isEmpty() && !period.start.equals(result.start)) return new Offer();
            result=period;
        }
        return result;
    }

    // Версия 1.0 записывала эту служебную подсказку только в конце условий.
    static boolean migrate(Offer o, LocalDate anchor) {
        Matcher m=LEGACY.matcher(o.condition);
        if (!m.find()) return false;
        if (o.start.isEmpty() && o.end.isEmpty()) assignDates(o,headerMonth(m.group(1),anchor));
        o.condition=o.condition.substring(0,m.start()).trim();
        return true;
    }

    private static String dates(String line, Offer o, LocalDate today) {
        try {
            Matcher m = PERIOD.matcher(line);
            if (m.matches()) {
                setMonth(o,m,today);
                return "";
            }
            m = RANGE.matcher(line);
            if (m.find()) {
                LocalDate end = date(m, 6, today);
                LocalDate start = m.group(5) == null ? date(m, 1, today) : end.withDayOfMonth(Integer.parseInt(m.group(5)));
                if (start.isAfter(end)) return line;
                o.start = start.toString();
                o.end = end.toString();
                return clean(m.replaceFirst(" "));
            }
            m = UNTIL.matcher(line);
            if (m.find()) {
                LocalDate d = date(m, 2, today);
                if (m.group(1).equalsIgnoreCase("с")) o.start = d.toString();
                else o.end = d.toString();
                return clean(m.replaceFirst(" "));
            }
        } catch (DateTimeException ignored) {
            // Неверную дату оставляем в исходном виде для ручной проверки.
        }
        return line;
    }

    private static String clean(String s) {
        return s.replaceAll("^[ :|•,;–—-]+|[ :|•,;–—-]+$", "").trim();
    }

    private static void append(Offer o, String terms) {
        if (!terms.isEmpty()) o.condition = o.condition.isEmpty() ? terms : o.condition + " · " + terms;
    }

    private static boolean category(String s) {
        return s.length() <= 80 && s.matches(".*\\p{L}.*") && !s.contains("%")
                && !service(s) && !HEADER.matcher(s).matches() && !TERMS.matcher(s).lookingAt();
    }

    private static void assignDates(Offer to, Offer from) {
        if (!from.start.isEmpty()) to.start = from.start;
        if (!from.end.isEmpty()) to.end = from.end;
    }

    public static List<Offer> parse(String text, LocalDate today) {
        List<Offer> result = new ArrayList<>();
        if (text == null) return result;
        Offer context = new Offer();
        // Условия из общего заголовка переживают смену карты. Условия самой карты — нет.
        Offer bankDefaults = null;
        Offer previous = null;
        String pending = "";
        for (String raw : text.replace('\r', '\n').split("[\\n\\f]+")) {
            String line = raw.replaceAll("[\\p{Zs}\\t]+", " ").trim();
            if (line.isEmpty()) continue;
            if (line.matches("^\\d{1,2}:\\d{2}.*%.*") || service(line)) {
                pending = "";
                previous = null;
                continue;
            }
            if (line.length() > 350) {
                pending = "";
                previous = null;
                continue;
            }
            Offer local = new Offer();
            String body = dates(line, local, today);
            if (body.isEmpty() || ((!local.start.isEmpty() || !local.end.isEmpty())
                    && re("^(?:срок|действует|действуют|период|включительно)$").matcher(body).matches())) {
                if (previous != null && !PERIOD.matcher(line).matches()) assignDates(previous, local);
                else {
                    context.start = local.start;
                    context.end = local.end;
                }
                pending = "";
                previous = null;
                continue;
            }
            if (!body.contains("%")) {
                Matcher card = CARD.matcher(body);
                if (BANK.matcher(body).matches()) {
                    if (!context.bank.isEmpty() || !context.card.isEmpty() || !result.isEmpty()) context = new Offer();
                    bankDefaults = null;
                    context.bank = re("^банк *: *").matcher(body).replaceFirst("");
                    assignDates(context, local);
                } else if (card.matches()) {
                    if (bankDefaults == null) bankDefaults = context.copy();
                    context = bankDefaults.copy();
                    context.card = cardName(card);
                    assignDates(context, local);
                } else if (TERMS.matcher(body).lookingAt()) {
                    if (previous != null) {
                        append(previous, body);
                        assignDates(previous, local);
                    } else {
                        append(context, body);
                        assignDates(context, local);
                    }
                    pending = "";
                    continue;
                } else if (RATE.matcher(pending).matches() && category(body)) {
                    line = pending + " " + line;
                    body = pending + " " + body;
                } else {
                    pending = category(body) ? line : "";
                    previous = null;
                    continue;
                }
                if (!body.contains("%")) {
                    pending = "";
                    previous = null;
                    continue;
                }
            }
            if (RATE.matcher(body).matches() && !pending.isEmpty() && !pending.contains("%")) {
                body = dates(pending, local, today) + " " + body;
            }
            pending = "";
            previous = null;
            Matcher rate = RATE.matcher(body);
            if (!rate.find() || body.indexOf('%') != body.lastIndexOf('%')) continue;
            String prefix=body.substring(0,rate.start());
            if (prefix.matches(".*(?:[+−/]|\\d[.,\\-–—]) *$") || prefix.matches("[\\-–—] *")) continue;
            String before = clean(body.substring(0, rate.start()));
            String after = clean(body.substring(rate.end()));
            if (service(before) || service(after)) continue;
            if (before.isEmpty() && after.isEmpty()) {
                if (line.equals(body)) pending = body;
                continue;
            }
            Offer draft = context.copy();
            assignDates(draft, local);
            draft.rate = rateValue(rate);
            if (draft.rate.isEmpty()) continue;
            if (rate.group(1) != null) append(draft, rate.group(1) + draft.rate + "%");
            String label = before.isEmpty() ? re("^на +").matcher(after).replaceFirst("") : before;
            Matcher terms = TERMS.matcher(label);
            if (terms.find()) {
                append(draft, clean(label.substring(terms.start())));
                label = clean(label.substring(0, terms.start()));
            }
            if (!before.isEmpty()) append(draft, after);
            if (!category(label)) continue;
            draft.category = label;
            if (Book.merchant(label)) draft.kind="Партнёр";
            result.add(draft);
            previous = draft;
        }
        return result;
    }
}
