package ru.cashback.widget;

import android.graphics.*;
import java.util.Locale;

/** Рисуем значки на устройстве. Строки не требуют загрузки логотипов из сети. */
final class BankIcon {
    private static final int[] COLORS={0xff5b60da,0xffd73269,0xff006e91,0xff147747,
            0xffb94a20,0xff8c46bc,0xff315cca,0xff146969};
    static Bitmap of(android.content.Context context,String bank) {
        Bitmap image=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(image);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        String id=Book.key(bank).replaceAll("[^а-яa-z0-9]","");
        IconPack.Badge custom=IconPack.current(context).find(bank);
        if (custom!=null) {
            p.setColor(custom.color);
            c.drawRoundRect(6,6,90,90,22,22,p);
            letter(c,p,custom.initials,custom.initials.length()==1?57:custom.initials.length()==2?40:30,custom.ink);
        } else if (id.matches("тбанк|тинькофф.*|tbank|tinkoff.*|тбан[кk]|т")) {
            p.setColor(0xffffdc33);
            Path shield=new Path();
            shield.moveTo(5,5); shield.lineTo(91,5); shield.lineTo(91,50);
            shield.quadTo(91,68,76,77); shield.lineTo(48,93); shield.lineTo(20,77);
            shield.quadTo(5,68,5,50); shield.close();
            c.drawPath(shield,p);
            p.setColor(0xff282627);
            c.drawRect(28,27,68,38,p);
            c.drawRect(41,36,55,64,p);
            c.drawRect(28,35,34,41,p);
            c.drawRect(62,35,68,41,p);
        } else if (id.matches("яндекс.*|yandex.*|картапэй|япэй|яpay|я")) {
            p.setShader(new LinearGradient(0,68,96,30,
                    new int[]{0xffff6756,0xffef529f,0xffb647f6,0xff7151ff},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(4,17,92,79,11,11,p);
            p.setShader(null);
            letter(c,p,"Я",53,Color.WHITE);
        } else if(id.startsWith("сбер") || id.startsWith("sber")) {
            p.setShader(new LinearGradient(10,77,80,7,0xff03a955,0xffa4ea39,Shader.TileMode.CLAMP));
            c.drawCircle(48,48,43,p);
            p.setShader(null);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(10); p.setStyle(Paint.Style.STROKE);
            Path mark=new Path();
            mark.moveTo(21,41);mark.lineTo(43,58);mark.lineTo(85,24);
            c.drawPath(mark,p);
        } else {
            String[] parts=bank.trim().split("[\\s-]+");
            String symbol=initial(parts[0]);
            if (parts.length>1 && !parts[1].equalsIgnoreCase("банк")) symbol+=initial(parts[1]);
            int color=COLORS[Math.floorMod(id.hashCode(),COLORS.length)];
            if (id.startsWith("альфа") || id.startsWith("alfa")) {color=0xfffa4134;symbol="А";}
            if (id.startsWith("втб") || id.startsWith("vtb")) {color=0xff2063fa;symbol="ВТБ";}
            if (id.startsWith("озон") || id.startsWith("ozon")) {color=0xff116aff;symbol="OZ";}
            p.setColor(color);
            c.drawRoundRect(6,6,90,90,22,22,p);
            letter(c,p,symbol,symbol.length()==1?57:symbol.length()==2?40:32,Color.WHITE);
        }
        return image;
    }
    private static String initial(String s) {
        return s.isEmpty()?"":s.substring(0,s.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
    }
    private static void letter(Canvas c,Paint p,String text,int size,int color) {
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        p.setTextSize(size);
        c.drawText(text,48,48-(p.ascent()+p.descent())/2,p);
    }
}
