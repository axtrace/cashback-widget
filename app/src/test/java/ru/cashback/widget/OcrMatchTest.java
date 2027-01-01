package ru.cashback.widget;

import java.time.LocalDate;
import java.util.*;

public final class OcrMatchTest {
    private static int checked;
    private static void eq(String expected,String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Ожидалось «"+expected+"», получили «"+actual+"»");
        checked++;
    }
    private static List<Offer> read(String text) {
        List<Offer> rows=Parser.parse(text,LocalDate.of(2028,1,1));
        for (Offer row:rows) CategoryDictionary.normalizeOcr(row);
        return rows;
    }
    private static Offer only(String line) {
        List<Offer> rows=read(line);
        if (rows.size()!=1) throw new AssertionError("Строка "+line+" дала "+rows.size()+" предложений");
        return rows.get(0);
    }
    public static void main(String[] args) {
        for (String icon:new String[]{"о","О","o","©","|=)","(>","◯","ф","?"}) {
            Offer o=only(icon+" 5% Аптеки ?");
            eq("Аптеки",o.category);
            eq("5",o.rate);
            eq("",o.condition);
            eq("",o.bank);
        }
        // Цифру 0 перед ставкой нельзя надёжно отличить от части дроби.
        Offer ambiguous=Parser.parseOcr("0 5% Аптеки ?",LocalDate.of(2028,1,1)).get(0);
        eq("Аптеки",ambiguous.category);
        eq("",ambiguous.rate);
        eq("",ambiguous.bank);
        eq("0 5%",ambiguous.rateWarning);
        eq("Спорттовары",only("о 5% Спорттовары?").category);
        eq("Автоуслуги",only("|=) 5% Автоуслуги ?").category);
        eq("Аптеки",only("о 5%\nАптеки ?").category);
        eq("Аптеки",only("Аптеки ? 5%").category);
        eq("Аптеки",only("5% на Аптеки ?").category);
        eq("Аптеки",only("о 5% Aптeки ?").category);
        eq("Аптеки",only("о 5% Атпеки ?").category);
        eq("Аптеки",only("Атеки 5%").category);
        eq("Аптеки",only("5% Апттеки").category);
        eq("Аптеки",only("5% Аптека").category);
        eq("Спорттовары",only("5% Сп0рттовары").category);
        eq("Спорттовары",only("5% Спортивные товры").category);
        eq("Супермаркеты",only("Супермаркты 6%").category);
        eq("Супермаркеты",only("Суперморкетъ 6%").category);
        eq("Кафе и рестораны",only("5% Кафе и ресторны").category);
        eq("Все покупки на кассе",only("1% Все покупки на касе").category);
        eq("Все покупки",only("1% Всепокупки").category);
        eq("Автоуслуги",only("о 5% Автоуслуги ? только онлайн").category);
        Offer o=only("Банк: Север\nКарта: Мир •• 1234\nв январе\nо до 5,125% Аптекн ? только онлайн");
        eq("Аптеки",o.category);
        eq("Аптекн",o.ocrOriginal);
        eq("Север",o.bank);
        eq("Мир •• 1234",o.card);
        eq("до 5.125% · только онлайн",o.condition);
        eq("5.125",o.rate);
        eq("2028-01-31",o.end);
        eq("Аптекн",o.copy().ocrOriginal);
        eq("Аптекн",CategoryDictionary.normalize("Аптекн"));
        eq("только онлайн",only("Спорттовары 3% только онлайн").condition);
        eq("Аптеки",only("Верный 5% Аптеки").condition);
        eq("Верный",only("Верный 5% Аптеки").category);
        for (String s:Arrays.asList("Аптеки+","Аптеки 36,6","Аптеки и медицина","Яндекс Заправки","СберЗдоровье",
                "Верный","Аскона","Спортмастер","Такси Комфорт+","S7 Airlines","Кит","Кино+","М.Видео",
                "Кино и кафе","Химчистка","Все покупки на кассе магазина","Цветы Онлайн","Аптеки у дома",
                "Доставка цветов","Кинотеатр Парк","Спорт и досуг","Автотовары и запчасти","Кафа","АЗД")) {
            eq(s,CategoryDictionary.ocrName(s));
        }
        for (String kind:Arrays.asList("Партнёр","Сервис")) {
            Offer partner=new Offer();
            partner.category="Аптекн";
            partner.kind=kind;
            CategoryDictionary.normalizeOcr(partner);
            eq("Аптекн",partner.category);
            eq("",partner.ocrOriginal);
        }
        for (String s:Arrays.asList("о 5% ?","5% 0","0 5%","о 5% Активировать ?","о 5% ВТБ","о 5% Карта Мир",
                "0 5% только онлайн","о -7% Аптеки","5% Аптеки 10%","о 5% Условия ?","О 0% Кино"))
            if (!read(s).isEmpty()) throw new AssertionError("Ложная запись: "+s); else checked++;
        for (String title:CategoryDictionary.suggestions("")) eq(title,CategoryDictionary.ocrName(title));
        System.out.println("OcrMatchTest OK, проверок "+checked);
    }
}
