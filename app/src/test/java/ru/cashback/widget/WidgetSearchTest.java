package ru.cashback.widget;

import java.time.LocalDate;
import java.util.*;

public final class WidgetSearchTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Проверка поиска "+(checks+1));
        checks++;
    }

    private static Offer offer(String bank,String name,String rate) {
        Offer o=new Offer();
        o.bank=bank;
        o.category=name;
        o.rate=rate;
        return o;
    }

    private static void positions() {
        // Шапка занимает x=30…330, кнопки идут справа налево: ⋯, +, поиск.
        SearchPosition search=SearchPosition.place(1,360,760,300,SearchPosition.Anchor.SEARCH,202,94,38,46);
        SearchPosition menu=SearchPosition.place(1,360,760,300,SearchPosition.Anchor.MENU,278,94,38,46);
        check(search.left==30 && search.top==93 && search.width==300 && !search.preview);
        check(menu.left==search.left && menu.top==search.top);
        SearchPosition widget=SearchPosition.place(1,360,760,285,SearchPosition.Anchor.SEARCH,30,90,300,190);
        check(widget.left==30 && widget.top==90 && widget.width==300);
        SearchPosition empty=SearchPosition.place(1,360,760,300,SearchPosition.Anchor.EMPTY,44,176,272,104);
        check(empty.left==30 && empty.top==90 && !empty.preview);
        SearchPosition aboveIme=SearchPosition.place(2,720,640,300,SearchPosition.Anchor.MENU,556,990,76,92);
        check(aboveIme.preview && aboveIme.top+164<=640 && aboveIme.left==60);
        SearchPosition small=SearchPosition.place(1,360,440,140,SearchPosition.Anchor.MENU,311,0,38,46);
        check(small.left+small.width<=360 && small.width>=220 && small.top==0);
        SearchPosition fallback=SearchPosition.place(1,200,440,350,SearchPosition.Anchor.SEARCH,0,0,0,0);
        check(fallback.left>=0 && fallback.width+fallback.left<=200 && fallback.top<=10 && fallback.preview);
    }

    public static void main(String[] args) {
        LocalDate day=LocalDate.of(2026,12,20);
        Offer past=offer("А","Супермаркеты","99");
        past.end=day.minusDays(1).toString();
        Offer next=offer("Б","Супермаркеты","88");
        next.start=day.plusDays(1).toString();
        List<Offer> data=Arrays.asList(offer("А","Супермаркеты","5.5"),offer("Б","Супермаркеты","5"),
                offer("Б","Кошелёк","6"),offer("А","Аптеки","3"),past,next);
        for (Book.Order order:Book.Order.values()) {
            List<Book.Row> hits=Book.rows(data,false,day,"",order,"  сУПеР ");
            check(hits.size()==1 && hits.get(0).bank.equals("А"));
            check(Book.rows(data,false,day,"Б",order,"supermarket").get(0).rate.equals("5%"));
            check(Book.rows(data,false,day,"",order,"КОШЕЛЕК").size()==1);
            check(Book.rows(data,true,day,"А",order,"КОШЕЛЁК").isEmpty());
            check(Book.rows(data,true,day,"",order,"супер").size()==2);
            check(Book.rows(data,true,day,"Б",order,"супер").get(0).heading.isEmpty());
            check(Book.rows(data,false,day,"",order,"").size()==3);
            check(Book.rows(data,true,day,"",order,"").size()==4);
            check(Book.rows(data,false,day,"А",order,"").size()==2);
            check(Book.rows(data,false,day,"",order,"несуществующая").isEmpty());
        }
        check(data.size()==6 && data.get(0).category.equals("Супермаркеты"));
        List<Offer> longList=new ArrayList<>(data);
        for (int i=0;i<80;i++) longList.add(offer("В","Магазин "+i,"5"));
        check(Book.rows(longList,false,day,"",Book.Order.GENERAL,"магазин").size()==80);
        check(Book.rows(longList,false,day,"",Book.Order.GENERAL,"магазин 63").size()==1);
        check(Book.rows(longList,false,day,"",Book.Order.GENERAL,"магазин 631").isEmpty());
        check(Book.rows(longList,false,day,"",Book.Order.GENERAL,"").size()==83);
        positions();
        System.out.println("WidgetSearchTest OK, проверок "+checks);
    }
}
