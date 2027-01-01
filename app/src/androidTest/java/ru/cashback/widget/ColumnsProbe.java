package ru.cashback.widget;

import android.graphics.*;

final class ColumnsProbe {
    private static Bitmap page(boolean light) {
        Bitmap image=Bitmap.createBitmap(600,1100,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        int background=light?Color.WHITE:0xff131313;
        canvas.drawColor(background);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setColor(light?Color.BLACK:Color.WHITE);
        paint.setTextSize(34);
        canvas.drawText("Свои плюсы",202,120,paint);
        String[] names={"Книги","Кино","Получить"};
        String[] rates={"7%","3%","9%"};
        for(int i=0;i<names.length;i++){
            int y=305+102*i;
            paint.setTextSize(29);
            paint.setColor(light?Color.BLACK:Color.WHITE);
            canvas.drawText(names[i],123,y+10,paint);
            paint.setTextSize(26);
            int violet=light?0xff842bde:0xffb378ff;
            paint.setColor(violet);
            canvas.drawText(rates[i],561-paint.measureText(rates[i]),y+9,paint);
            canvas.drawCircle(496,y,13,paint);
            paint.setColor(background);
            canvas.drawRect(489,y-1,503,y+1,paint);
            canvas.drawRect(495,y-7,497,y+7,paint);
        }
        return image;
    }

    private static Bitmap leftPage() {
        Bitmap image=Bitmap.createBitmap(900,1700,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        canvas.drawColor(Color.WHITE);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextSize(43);
        canvas.drawText("Повышенный кэшбэк",80,185,paint);
        canvas.drawText("в марте",80,240,paint);
        String[] rows={"3% Топливо","7% Аптеки","5% Кино","1% Кафе"};
        paint.setTextSize(38);
        for(int i=0;i<rows.length;i++) {
            int y=430+175*i;
            paint.setColor(0xff208b60);
            canvas.drawCircle(93,y-12,44,paint);
            paint.setColor(0xff181818);
            canvas.drawText(rows[i],183,y,paint);
            if(i==0) {
                canvas.drawText("в Городе",183,y+52,paint);
                canvas.drawText("Перейти",601,y,paint);
            }
            canvas.drawText("?",743,y+38,paint);
        }
        return image;
    }

    static void verify(Reader reader) {
        Reader.Page left=reader.scan(leftPage());
        StringBuilder items=new StringBuilder();
        for (Offer o:left.drafts) {
            if (!o.condition.isEmpty() || !o.bank.isEmpty()) throw new AssertionError("Лишние сведения "+LayoutProbe.show(left.drafts)+" "+left.text);
            items.append(o.category).append("/").append(o.rate).append(" ");
        }
        if (!"Топливо в Городе/3 Аптеки/7 Кино/5 Кафе/1 ".contentEquals(items))
            throw new AssertionError("Проценты слева · "+items);
        for(boolean light:new boolean[]{true,false}){
            Reader.Page result=reader.scan(page(light));
            StringBuilder rows=new StringBuilder();
            for(Offer o:result.drafts) rows.append(o.program).append('/').append(o.category).append('/').append(o.rate).append(' ');
            if (!"Свои плюсы/Книги/7 Свои плюсы/Кино/3 ".contentEquals(rows))
                throw new AssertionError((light?"Светлая":"Тёмная")+" тема · "+rows);
        }
    }
}
