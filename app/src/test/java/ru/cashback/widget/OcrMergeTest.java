package ru.cashback.widget;

import java.time.LocalDate;
import java.util.*;

public final class OcrMergeTest {
    private static int checked;
    private static final LocalDate DATE=LocalDate.of(2028,1,1);
    private static void eq(Object expected,Object actual) {
        if (!expected.equals(actual)) throw new AssertionError((checked+1)+": "+expected+" != "+actual);
        checked++;
    }
    private static List<Offer> read(String text) {
        List<Offer> rows=Parser.parseOcr(text,DATE);
        for (Offer row:rows) CategoryDictionary.normalizeOcr(row);
        return rows;
    }
    private static Offer only(List<Offer> rows) {
        eq(1,rows.size());
        return rows.get(0);
    }
    private static List<Offer> merge(String full,String columns) {
        return OcrMerge.combine(read(full),read(columns));
    }
    private static void uncertain(Offer row) {
        eq("Аптеки",row.category);
        eq("",row.rate);
        eq(false,row.rateWarning.isEmpty());
        Offer draft=only(Batch.applied(Collections.singletonList(row),"Север","Мир","","",false));
        eq("Север",draft.bank);
        eq(row.rateWarning,draft.rateWarning);
        try {
            Book.validated(draft);
            throw new AssertionError("Сохранена сомнительная ставка");
        } catch (IllegalArgumentException ex) { eq(true,ex.getMessage().contains("процент")); }
        draft.rate="2,075";
        eq("2.075",Book.validated(draft).rate);
        eq("",Book.validated(draft).rateWarning);
    }
    public static void main(String[] args) {
        for (String token:new String[]{"0 , 5%","0, 5%","0 . 5%","1 5%","1\u00a05%","0 5%","-7%","− 7%",
                "0%","100,01%","1–5%","1 / 5%","0,0001%","1 2 3%","5% или 7%","5% 7%","5% 5%"}) {
            for (String line:new String[]{token+" Аптеки","Аптеки "+token}) {
                eq(0,Parser.parse(line,DATE).size());
                uncertain(only(read(line)));
                uncertain(only(merge(line,"5% Аптеки")));
            }
        }
        uncertain(only(read("о - 7% Аптеки")));
        uncertain(only(read("0 5% Аптеки ?")));
        uncertain(only(merge("Аптеки 5%","7% Аптеки")));
        uncertain(only(merge("Аптеки 7%","1 5% Аптеки")));
        for (String token:new String[]{"0,5","1,025","0,005","15","100","2.75"}) {
            for (String line:new String[]{token+"% Аптеки","Аптеки "+token+"%"}) {
                Offer row=only(read(line));
                eq(token.replace(',','.'),row.rate);
                eq("",row.rateWarning);
            }
        }
        uncertain(only(read("Аптеки-7%")));
        uncertain(only(read("до 15.01 -7% Аптеки")));
        uncertain(only(read("Аптеки от 3 до 5%")));
        uncertain(only(read("от 3 до 5% Аптеки")));
        eq(0,read("Скидка до 50%").size());
        eq("5",only(read("Аптеки5%")).rate);
        eq("5",only(read("5%Аптеки")).rate);
        uncertain(only(read("1 5%\nАптеки")));
        uncertain(only(read("Аптеки\n0 , 5%")));
        eq("Север",Parser.columnBank("12:31 70%\nБанк: Север\nКино 5%"));
        eq(true,Parser.columnBank("Банк: Север\nАптеки 5%\nБанк: Восток\nКино 5%")==null);
        eq("только онлайн",only(merge("5% Аптеки\n?\nтолько онлайн","Аптеки 5%")).condition);
        List<Offer> split=merge("5% Аптеки только онлайн\n5% Аптеки по QR","5% Аптеки по QR\n5% Аптеки только онлайн");
        eq("только онлайн",split.get(0).condition);
        eq("по QR",split.get(1).condition);
        eq("Спортс",only(read("5% Спортс")).category);
        eq("S7 Airlines",only(read("S7 Airlines 5%")).category);
        eq("Комфорт+",only(read("Комфорт+ 7%")).category);
        eq("5",only(read("Кино — 5%")).rate);
        eq(0,read("Кэшбэк до 10%\n1 5% Получить\n20% Условия\n5% Коммунальные...").size());
        for (String gap:new String[]{" ","\n","       "}) {
            Offer row=only(merge("Банк: Север\nКарта: Мир\nв январе\n5% Аптеки"+gap+"только онлайн","5% Аптеки"));
            eq("Север",row.bank);
            eq("Мир",row.card);
            eq("2028-01-31",row.end);
            eq("только онлайн",row.condition);
        }
        eq("только онлайн",only(merge("Аптеки 5% только онлайн","5% Аптеки только онлайн")).condition);
        eq("до 7.5% · только онлайн",only(merge("Аптеки до 7,5% только онлайн","7,5% Аптеки")).condition);
        eq("Аптекн",only(merge("Аптекн 5%","5% Аптеки")).ocrOriginal);
        eq(2,merge("Банк: Север\nКино 3%","Банк: Восток\nКино 3%").size());
        eq(2,merge("Карта: Мир\nКино 3%","Карта: Другая\nКино 3%").size());
        eq(2,merge("Все покупки на кассе 1%","Все покупки 1%").size());
        eq(2,merge("Комфорт+ 5%","Комфорт 5%").size());
        eq("Топливо в Городе",only(merge("OC) 4% Топливо Перейти","4% Топливо в Городе")).category);
        eq("Электроника и бытовая техника",only(merge("5% Электроника и бытовая","5% Электроника и бытовая техника")).category);
        eq("",only(merge("ГА 5% Аптеки ?","5% Аптеки")).condition);
        eq("Животные",only(merge("® 5% Животные 2","5% Животные")).category);
        for (String side:new String[]{"7% Спорттовары","Спорттовары 7%"}) {
            List<Offer> rows=merge("Банк: Север\n5% Аптеки\n"+side+"\n3% Кино","5% Аптеки\n3% Кино\n1% Кафе");
            eq(4,rows.size());
            eq("Спорттовары",rows.get(1).category);
            for (Offer o:rows) eq("Север",o.bank);
        }
        List<Offer> full=read("5% Аптеки\n7% Аптеки\nКино 1%\nКино 1%");
        List<Offer> cols=read("5% Аптеки\n7% Аптеки\nКино 1%\nКино 1%");
        for (int i=0;i<16;i++) {
            Collections.shuffle(cols,new Random(i));
            List<Offer> rows=OcrMerge.combine(full,cols);
            eq(full.size(),rows.size());
            for(int j=0;j<full.size();j++) {
                eq(full.get(j).category,rows.get(j).category);
                eq(full.get(j).rate,rows.get(j).rate);
            }
        }
        List<Offer> pay=read("Книги 10%");
        pay.get(0).bank="Яндекс Пэй";
        pay.get(0).program="Свои плюсы";
        List<Offer> all=OcrMerge.combine(read("50% кэшбэка в магазине\nКниги 10% только онлайн\nКино 3%"),pay);
        eq(2,all.size());
        eq("только онлайн",all.get(0).condition);
        eq("Кино",all.get(1).category);
        eq("Яндекс Пэй",all.get(1).bank);
        System.out.println("OcrMergeTest OK, проверок "+checked);
    }
}
