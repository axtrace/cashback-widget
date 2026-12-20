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

    private static void checkKeys(String letters,int count) {
        List<String> groups=LetterKeys.groups(letters,count);
        check(groups.size()<=count && String.join("",groups).equals(letters));
        for (String part:groups) {
            check(!LetterKeys.label(part).isEmpty());
            if (part.length()>1) {
                check(part.length()<letters.length());
                checkKeys(part,count);
            }
        }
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
        for (String alphabet:LetterKeys.ALPHABETS) {
            for (int cols=2;cols<=9;cols++) checkKeys(alphabet,cols);
        }
        check(LetterKeys.backspace("такси+").equals("такси"));
        check(LetterKeys.backspace("").isEmpty());
        check(LetterKeys.append("кошел","ё").equals("кошелё"));
        String limit=String.join("",Collections.nCopies(64,"а"));
        check(LetterKeys.append(limit,"б").equals(limit));
        System.out.println("WidgetSearchTest OK, проверок "+checks);
    }
}
