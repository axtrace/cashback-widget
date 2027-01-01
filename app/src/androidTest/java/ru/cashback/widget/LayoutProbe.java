package ru.cashback.widget;
import android.graphics.*;
import java.util.*;

final class LayoutProbe {
    static Bitmap input(int layout){
        Bitmap b=Bitmap.createBitmap(900,1700,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b); c.drawColor(Color.WHITE);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        p.setColor(0xff181818); p.setTextSize(42);
        c.drawText("Повышенный кэшбэк",80,145,p);
        p.setTextSize(38);
        c.drawText("Банк: Север",80,215,p);
        c.drawText("в январе",80,285,p);
        String[] names={"5% Аптеки","7% Спорттовары","3% Кино","1% Кафе"};
        if(layout==2)names[1]="Спорттовары 7%";
        if(layout==3)names[1]="7% Спорттовары только онлайн";
        if(layout==4)names[1]="0 , 5% Спорттовары";
        if(layout==5)names[1]="1 5% Спорттовары";
        if(layout==6)names[1]="0,5% Спорттовары";
        if(layout==7) c.drawText("только онлайн",183,488,p);
        if(layout==8) c.drawText("только онлайн",505,430,p);
        if(layout==9) names[1]="15% Спорттовары";
        if(layout==10) names[1]="Спорттовары 7% только онлайн";
        if(layout==11) names[1]="Спорттовары 1 5%";
        if(layout==12) names[1]="7% Спорттовары по QR";
        if(layout==13) {
            c.drawText("Карта: Мир",80,352,p);
            c.drawText("только онлайн",183,488,p);
        }
        if(layout==14) names[1]="0,005% Спорттовары";
        for(int i=0;i<names.length;i++){
            int y=430+175*i;
            int x=layout==1 && i==1?300:183;
            c.drawText(names[i],x,y,p);
        }
        return b;
    }
    static String show(List<Offer> offers){
        StringBuilder sb=new StringBuilder();
        for(Offer o:offers) sb.append("(").append(o.bank).append("|").append(o.category).append("|").append(o.rate).append("|").append(o.condition).append(")");
        return sb.toString();
    }
    static void verify(Reader reader) {
        String[] names={"Аптеки","Спорттовары","Кино","Кафе"};
        for(int mode=0;mode<15;mode++){
            Reader.Page page=reader.scan(input(mode));
            String[] rates={"5","7","3","1"};
            if (mode==4 || mode==5 || mode==11) rates[1]="";
            if (mode==6) rates[1]="0.5";
            if (mode==14) rates[1]="0.005";
            if (mode==9) rates[1]="15";
            if (page.drafts.size()!=4) throw new AssertionError("Число строк "+mode+" "+show(page.drafts));
            for(int i=0;i<4;i++){
                Offer o=page.drafts.get(i);
                String terms=((mode==3 || mode==10) && i==1 || (mode==7 || mode==8 || mode==13) && i==0)
                        ?"только онлайн":mode==12 && i==1?"по QR":"";
                if (mode==13 && !"Мир".equals(o.card)) throw new AssertionError("Потеря карты "+o.card);
                if (!names[i].equals(o.category) || !rates[i].equals(o.rate)
                        || o.rateWarning.isEmpty()==o.rate.isEmpty() || !"Север".equals(o.bank)
                        || !terms.equals(o.condition) || !o.end.endsWith("-01-31"))
                    throw new AssertionError("Макет "+mode+", строка "+i+" "+show(page.drafts)+" "+page.text);
            }
        }
    }
}
