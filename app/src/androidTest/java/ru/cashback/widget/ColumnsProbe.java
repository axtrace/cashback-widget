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

    static void verify(Reader reader) {
        for(boolean light:new boolean[]{true,false}){
            Reader.Page result=reader.scan(page(light));
            StringBuilder rows=new StringBuilder();
            for(Offer o:result.drafts) rows.append(o.program).append('/').append(o.category).append('/').append(o.rate).append(' ');
            if (!"Свои плюсы/Книги/7 Свои плюсы/Кино/3 ".contentEquals(rows))
                throw new AssertionError((light?"Светлая":"Тёмная")+" тема · "+rows);
        }
    }
}
