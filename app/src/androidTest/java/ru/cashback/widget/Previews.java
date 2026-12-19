package ru.cashback.widget;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.io.*;

/** Экспорт демонстрационных ресурсов только по явной команде инструментального теста. */
final class Previews {
    private static void write(Context c,Bitmap bitmap,String name) throws IOException {
        try (FileOutputStream stream=new FileOutputStream(new File(c.getCacheDir(),name+".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
    }
    static void export(Context c) throws IOException {
        Bitmap icon=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888);
        Drawable logo=c.getApplicationInfo().loadIcon(c.getPackageManager());
        logo.setBounds(0,0,1024,1024);
        logo.draw(new Canvas(icon));
        write(c,icon,"kesha");
        for (int[] dim:new int[][]{{2,2,3},{4,2,3},{4,3,6},{4,4,8}}) {
            int w=dim[0]*190,h=dim[1]*190;
            boolean small=dim[0]==2;
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(image);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            p.setColor(0xff172841);
            canvas.drawRoundRect(0,0,w,h,48,48,p);
            logo.setBounds(20,16,92,88);logo.draw(canvas);
            p.setTextSize(39); p.setColor(Color.WHITE);
            p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            canvas.drawText("Кеша",102,66,p);
            p.setColor(0xff72e2ae);
            canvas.drawRoundRect(100,91,198,96,2,2,p);
            p.setColor(0xff344963);canvas.drawRect(25,97,w-25,100,p);
            p.setColor(0xffbcd0e6);canvas.drawText("⋯",w-70,65,p);
            String[] banks={"Т-Банк","Яндекс Пэй","Сбер","Т-Банк","Яндекс Пэй","Т-Банк","Яндекс Пэй","Сбер"};
            if (!small) for(int i=0;i<3;i++) canvas.drawBitmap(BankIcon.of(c,banks[i]),null,new Rect(260+85*i,18,324+85*i,82),p);
            String[] labels={"Все покупки",small?"Книги":"Супермаркеты","Аптеки","Кафе","Кино","Такси","Цветы","Зоотовары"};
            int[] rates={1,10,8,7,5,4,3,2};
            for (int j=0;j<dim[2];j++) {
                int cy=110+(int)((j+.5)*(h-130)/dim[2]);
                p.setTextSize(small?31:39);
                p.setColor(0xfff5f9ff);
                p.setTypeface(Typeface.DEFAULT);
                canvas.drawText(labels[j],small?18:32,cy+13,p);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText(rates[j]+"%",w-96,cy+13,p);
                p.setTextAlign(Paint.Align.LEFT);
                canvas.drawBitmap(BankIcon.of(c,banks[j]),null,new Rect(w-80,cy-28,w-24,cy+28),p);
            }
            write(c,image,"preview_"+dim[0]+"x"+dim[1]);
        }
    }
}
