package ru.cashback.widget;

import java.time.LocalDate;
import java.util.*;

public final class OrderTest {
    private static int n;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Сортировка, проверка "+(n+1));
        n++;
    }
    private static final LocalDate NOW=LocalDate.of(2028,2,2);
    private static Offer sample(String title,String rate,String kind,String bank) {
        Offer o=new Offer();
        o.category=title; o.rate=rate; o.bank=bank; o.kind=kind; o.card="Мир";
        return Book.validated(o);
    }
    private static Offer sample(String name,String rate) {
        return sample(name,rate,"Категория","Банк");
    }
    private static List<String> titles(List<Book.Row> rows) {
        List<String> out=new ArrayList<>();
        for(Book.Row row:rows) out.add(row.title);
        return out;
    }
    public static void main(String[] args) {
        Offer basic=sample("Все покупки","1");
        Offer market=sample("Супермаркеты","7,51");
        Offer competitor=sample("Супермаркеты","1,5","Категория","Юг");
        Offer vendor=sample("Аскона","30");
        Offer partner=sample("Магазин","15","Партнёр","Банк");
        Offer taxi=sample("Такси","20","Сервис","Банк");
        Offer old=sample("Уже истекло","60"); old.end="2028-02-01";
        List<Offer> data=Arrays.asList(competitor,vendor,partner,taxi,basic,
                sample("Спорт","7,5"),sample("Книги","7,510"),market,old);
        List<String> expected=Arrays.asList("Все покупки","Книги","Супермаркеты","Спорт",
                "Партнёр · Аскона","Сервис · Такси","Партнёр · Магазин");
        check(titles(Book.rows(data,false,NOW)).equals(expected));
        check(titles(Book.rows(data,true,NOW,"Банк",Book.Order.GENERAL)).equals(expected));
        check(titles(Book.rows(data,false,NOW,"Юг",Book.Order.RATE)).equals(Collections.singletonList("Супермаркеты")));
        check(Book.rows(data,false,NOW,"Юг",Book.Order.ALPHA).get(0).rate.equals("1,5%"));
        check(titles(Book.rows(data,false,NOW,"",Book.Order.RATE)).equals(Arrays.asList(
                "Партнёр · Аскона","Сервис · Такси","Партнёр · Магазин","Книги","Супермаркеты","Спорт","Все покупки")));
        check(titles(Book.rows(data,false,NOW,"",Book.Order.ALPHA)).equals(Arrays.asList(
                "Партнёр · Аскона","Все покупки","Книги","Партнёр · Магазин","Спорт","Супермаркеты","Сервис · Такси")));
        check(Book.groups(data,false,NOW,Book.Order.ALPHA).get(5).offers.get(0)==market);
        check(Book.rows(data,true,NOW,"Банк",Book.Order.RATE).get(0).title.contains("Аскона"));
        check(Book.Order.read(null)==Book.Order.GENERAL && Book.Order.read("invalid")==Book.Order.GENERAL);
        for(String all:Arrays.asList("На все покупки","Все покупки по карте","Все категории","Любые покупки",
                "на всё","За все покупки","Кэшбэк на любые покупки","Во всех категориях","Все траты","Все расходы",
                "Все покупки!","За любые покупки","ВСЁ","На любые товары","All purchases"))
            check(Book.rows(Arrays.asList(market,sample(all,"0,1")),false,NOW).get(0).title.equals(all));
        for(String offer:Arrays.asList("Все покупки в магазине","Все покупки онлайн","На всё в Асконе"))
            check(Book.rows(Arrays.asList(sample(offer,"1"),market),false,NOW).get(0).title.equals(market.category));
        for(String merchant:Arrays.asList("Аскона","Askona","Аскона.ru","В «Асконе»"))
            check(Book.rows(Arrays.asList(sample(merchant,"80"),market),false,NOW).get(0).title.equals(market.category));
        Offer typed=vendor.copy();typed.kind="Партнёр";
        check(Book.clashes(data,typed)==null);
        check(Parser.parse("Аскона 15%",NOW).get(0).kind.equals("Партнёр"));
        check(vendor.kind.equals("Категория") && data.get(0)==competitor);
        System.out.println("OrderTest OK, проверок "+n);
    }
}
