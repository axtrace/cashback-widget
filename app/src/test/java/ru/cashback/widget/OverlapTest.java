package ru.cashback.widget;

import java.util.*;

public final class OverlapTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Проверка "+(checks+1));
        checks++;
    }

    private static Offer sample(String category) {
        Offer o=new Offer();
        o.bank="Север";
        o.category=category;
        o.rate="1.025";
        o.program="Плюсы";
        return Book.validated(o);
    }
    public static void main(String[] args) {
        Offer base=sample("Все покупки");
        check(Book.compare(base,base.copy())==Book.Match.IDENTICAL);
        Offer changed=base.copy();
        changed.condition="В приложении";
        check(Book.compare(base,changed)==Book.Match.CHECK);
        changed=base.copy();
        changed.bank="Восток";
        check(Book.compare(base,changed)==Book.Match.DISTINCT);
        changed=base.copy();
        changed.program="";
        check(Book.compare(base,changed)==Book.Match.CHECK);
        check(Book.compare(changed,changed.copy())==Book.Match.CHECK);
        check(Book.compare(sample("Комфорт"),sample("Комфорт+"))==Book.Match.DISTINCT);
        check(Book.compare(base,sample("Все покупки на кассе"))==Book.Match.DISTINCT);
        check(Batch.applied(Collections.singletonList(base),"Восток","","","",true).get(0).program.isEmpty());
        List<Offer> data=new ArrayList<>(Arrays.asList(base,base.copy(),sample("Кино"),sample("Аптеки"),
                sample("Аптеки"),sample("Кино"),sample("Все покупки на кассе")));
        for(int i=0;i<8;i++) {
            Collections.shuffle(data,new Random(i));
            List<Offer> saved=new ArrayList<>();
            for(int j=0;j<2;j++) {
                for(Offer next:data) {
                    List<Offer> matches=Book.clashes(saved,next);
                    if (matches!=null) {
                        check(matches.isEmpty());
                        saved.add(next.copy());
                    }
                }
                check(saved.size()==4);
            }
        }
        check(CategoryDictionary.matches("Самолёты","ЛЕТ"));
        check(!CategoryDictionary.matches("Аптеки","кино"));
        System.out.println("OverlapTest OK, проверок "+checks);
    }
}
