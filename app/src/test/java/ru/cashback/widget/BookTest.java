package ru.cashback.widget;

import java.time.LocalDate;
import java.util.*;

public final class BookTest {
    static int checks=0;
    static void check(boolean yes) {
        if (!yes) throw new AssertionError("Проверка "+(checks+1));
        checks++;
    }
    static void invalid(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException ex) {checks++; return;}
        throw new AssertionError("Нет ожидаемой ошибки");
    }
    static Offer example(String bank,String card,String category,String rate) {
        Offer o=new Offer();
        o.bank=bank; o.card=card; o.category=category; o.rate=rate;
        return Book.validated(o);
    }
    public static void main(String[] args) {
        LocalDate day=LocalDate.of(2026,12,19);
        Offer a=example("Север","Мир 1234","Супермаркеты","7,50 %");
        check(a.rate.equals("7.5"));
        check(Book.percent(a).equals("7,5%"));
        invalid(()->example("","","Аптеки","3"));
        for(String bad:new String[]{"0","110","5–10","4,1.5","3e1","-1","1,2222"})
            invalid(()->example("А","","Такси",bad));
        check(Book.iso("29.02.2028").equals("2028-02-29"));
        invalid(()->Book.iso("29.02.2027"));
        check(Book.active(a,day.plusYears(5)));
        Offer b=example("Восток","Дебетовая","супермаркеты","10");
        b.start="2026-12-19";
        b.end="2027-01-15";
        check(Book.active(b,day));
        check(Book.active(b,LocalDate.of(2027,1,1)));
        check(Book.active(b,LocalDate.of(2027,1,15)));
        check(!Book.active(b,LocalDate.of(2027,1,16)));
        check(!Book.active(b,day.minusDays(1)));
        Offer next=b.copy();
        next.start="2027-01-16";
        invalid(()->Book.validated(next));
        next.end="2027-03-01";
        check(Book.compare(b,next)==Book.Match.DISTINCT);
        Offer other=a.copy(); other.card="Мир 5678";
        check(Book.compare(a,other)==Book.Match.DISTINCT);
        Offer missing=a.copy(); missing.card="";
        check(Book.compare(a,missing)==Book.Match.CHECK);
        check(Book.compare(missing,missing.copy())==Book.Match.CHECK);
        Offer special=a.copy(); special.condition="Только онлайн";
        check(Book.compare(a,special)==Book.Match.CHECK);
        Offer rate=a.copy(); rate.rate="8";
        check(Book.compare(a,rate)==Book.Match.CHECK);
        check(Book.clashes(Arrays.asList(rate,special),a).size()==2);
        check(Book.clashes(Arrays.asList(rate,special,a),a.copy())==null);
        Offer partner=example("Север","Мир 1234","Супермаркеты","22");
        partner.kind="Партнёр";
        check(Book.compare(partner,a)==Book.Match.DISTINCT);
        List<Offer> data=Arrays.asList(a,b,next,partner,other,special);
        List<Book.Row> rows=Book.rows(data,false,day);
        check(rows.size()==2);
        check(rows.get(0).rate.equals("10%"));
        check(rows.get(0).bank.equals("Восток") && rows.get(0).detail.equals("Дебетовая · 19.12–15.01.2027"));
        check(rows.get(1).title.startsWith("Партнёр"));
        check(!rows.get(1).detail.contains("Срок неизвестен"));
        List<Book.Row> banks=Book.rows(data,true,day);
        check(banks.size()==5);
        check(banks.stream().filter(r->!r.heading.isEmpty()).count()==2);
        check(banks.stream().anyMatch(r->r.detail.contains("Только онлайн")));
        check(Book.rows(data,false,day.plusMonths(4)).get(0).rate.equals("7,5%"));
        check(Book.groups(data,false,day).get(0).offers.size()==4);
        Offer d=a.copy(); d.bank=""; d.card=""; d.category="Театр";
        Offer e=a.copy(); e.end="2027-01-25";
        List<Offer> batch=Arrays.asList(d,e);
        check(Batch.common(batch,false).equals("Север"));
        check(Batch.common(batch,true).equals("Мир 1234"));
        List<Offer> joined=Batch.applied(batch,"Север","Мир 1234","","31.12.2026",false);
        check(joined.get(0).card.equals(a.card));
        check(joined.get(0).end.equals("2026-12-31"));
        check(joined.get(1).end.equals("2027-01-25"));
        check(d.card.isEmpty() && d.bank.isEmpty());
        invalid(()->Batch.applied(batch,"Запад","","","",false));
        invalid(()->Batch.applied(Arrays.asList(a,other),"Север","Мир 1234","","",false));
        check(Batch.common(Arrays.asList(a,other),true).isEmpty());
        check(Batch.applied(Arrays.asList(a,other),"Север","","","",false).get(1).card.equals(other.card));
        for (Offer o:joined) check(Book.clashes(joined,o.copy())==null);
        check(Parser.parse("20:01 WiFi 73%\nПолучить 5%\nАптеки 5%",day).size()==1);
        check(Book.rows(data,false,day,"Север").get(0).rate.equals("7,5%"));
        check(Book.rows(data,true,day,"Север").stream().allMatch(r->r.heading.isEmpty()));
        check(Book.rows(data,false,day,"Нет такого банка").isEmpty());
        check(rows.get(1).detail.equals("Мир 1234"));
        check(Book.visible("карта не указана · Уточните год · Срок неизвестен").isEmpty());
        check(Book.visible("Лимит 200 ₽ · карта не указана · Только онлайн").equals("Лимит 200 ₽ · Только онлайн"));
        Offer old=example("Банк","","Кино","3");
        old.condition="Только онлайн · В декабре · уточните год";
        check(Parser.migrate(old,day));
        check(old.start.equals("2026-12-01") && old.end.equals("2026-12-31"));
        check(old.condition.equals("Только онлайн"));
        check(!Parser.migrate(old,day.plusYears(1)));
        check(!Book.active(old,day.plusYears(1)));
        check(Book.rows(Arrays.asList(old),true,day.plusYears(1)).isEmpty());
        old.condition="В июне · уточните год";
        check(Parser.migrate(old,day.plusYears(1)) && old.start.equals("2026-12-01") && old.end.equals("2026-12-31"));
        check(!Parser.migrate(a,day) && a.end.isEmpty() && a.start.isEmpty());
        check(Book.iso("2.7",day.plusYears(2)).equals("2028-07-02"));
        check(Book.iso("02.07.2031",day).equals("2031-07-02"));
        check(Book.rows(Arrays.asList(missing),true,day).get(0).detail.isEmpty());
        check(Book.rows(Arrays.asList(missing),false,day).get(0).detail.isEmpty());
        Offer info=example("Т-Банк","Мир •1234","Аптеки","5");
        for (boolean mode:new boolean[]{false,true}) {
            for (String filter:new String[]{"","Т-Банк"}) {
                info.end=""; info.start=""; info.condition="";
                check(Book.rows(Arrays.asList(info),mode,day,filter).get(0).detail.equals("Мир •1234"));
                info.end="2026-12-31";
                check(Book.rows(Arrays.asList(info),mode,day,filter).get(0).detail.equals("Мир •1234 · по 31.12"));
                info.start="2026-12-01"; info.condition="Только онлайн";
                check(Book.rows(Arrays.asList(info),mode,day,filter).get(0).detail.equals("Мир •1234 · дек. 2026 · Только онлайн"));
            }
        }
        info.card=""; info.start=""; info.condition="";
        check(Book.rows(Arrays.asList(info),false,day).get(0).detail.equals("по 31.12"));
        info.end="2027-01-03";
        check(Book.compactPeriod(info,day).equals("по 03.01.2027"));
        info.start="2025-11-25"; info.end="";
        check(Book.compactPeriod(info,day).equals("с 25.11.2025"));
        info.start="";info.card="Карта не указана"; info.condition="Срок неизвестен · Уточните год";
        check(Book.rows(Arrays.asList(info),false,day).get(0).detail.isEmpty());
        System.out.println("BookTest OK, проверок "+checks);
    }
}
