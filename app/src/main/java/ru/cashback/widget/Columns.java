package ru.cashback.widget;

import android.graphics.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.util.*;
import java.util.regex.*;

/** Распознавание списков с логотипами в тёмной теме.
 * Ищем строки по пикселям, не связываем позиции с конкретными категориями. */
final class Columns {
    private TessBaseAPI tess;
    private final java.util.function.Supplier<TessBaseAPI> latin;
    private final int w,h;
    private final int[] pixels;

    private final String lower;
    private final boolean pay;
    private final Offer period;
    private static final Pattern RATE = Pattern.compile("(\\d{1,3}(?:[.,]\\d{1,2})?)\\s*%");
    Columns(TessBaseAPI tess,Bitmap b,String text,java.util.function.Supplier<TessBaseAPI> latin) {
        this.latin=latin;
        this.tess=tess;
        w=b.getWidth(); h=b.getHeight();
        pixels=new int[w*h];
        b.getPixels(pixels,0,w,0,0,w,h);

        lower=Book.key(text).replaceAll("\\s+"," ");
        pay=lower.replace(" ","").contains("своиплюс") || lower.contains("яндекс пэй")
                || (h>w && w>=250 && Book.key(crop(.25,.78,x(.11),x(.26),8,110,7)).replace(" ","").contains("своиплюс"));
        period=Parser.headerMonth(lower,java.time.LocalDate.now());
    }
    private int x(double f) {return (int)(w*f);}
    private int channel(int x,int y,int shift) {return (pixels[y*w+x]>>shift)&255;}

    // Полосы ярких пикселей. Столбец суммы отделён от цветного значка.
    private List<int[]> bands(boolean right) {
        List<int[]> runs=new ArrayList<>();
        int start=-1,last=-1;
        for(int y=0;y<h;y++) {
            int count=0;
            for(int i=x(right?.789:.198);i<x(right?.94:.275);i++) {
                int b=channel(i,y,0), g=channel(i,y,8);
                if (right ? b>115 && (b-g>36 || g>145) : g>105) count++;
            }
            if (count>=Math.max(2,x(.006))) {
                if (start<0) start=y;
                last=y;
            }
            if (start>=0 && (y-last>x(.005) || y==h-1)) {
                if (last-start>=x(.019) && last-start<=x(.06)) runs.add(new int[]{start,last});
                start=-1;
            }
        }
        return runs;
    }

    private String crop(double left,double right,int top,int bottom,int shift,int gain,int mode) {
        int l=x(left), r=x(right);
        top=Math.max(0,top); bottom=Math.min(h,bottom);
        if (top>=bottom || l>=r) return "";
        int width=r-l,height=bottom-top;
        int[] values=new int[width*height];
        for (int j=0;j<height;j++) for(int i=0;i<width;i++) {
            int v=255-Math.min(255,channel(l+i,top+j,shift)*gain/100);
            values[j*width+i]=Color.rgb(v,v,v);
        }
        Bitmap b=Bitmap.createBitmap(values,width,height,Bitmap.Config.ARGB_8888);
        float scale=Math.max(1f,Math.min(6f,(mode==7?2400f:1400f)/w));
        Bitmap enlarged=Bitmap.createScaledBitmap(b,Math.round(width*scale),Math.round(height*scale),true);
        try {
            tess.setPageSegMode(mode);
            tess.setImage(enlarged);
            String result=tess.getUTF8Text();
            return result==null?"":result.trim();
        } finally {
            tess.clear();
            enlarged.recycle();
            if (b!=enlarged) b.recycle();
        }
    }

    private String percent(int cy) {
        for (int shift:new int[]{0,8,16}) {
            String s=crop(.85,.95,cy-x(.036),cy+x(.036),shift,160,7);
            Matcher m=RATE.matcher(s);
            if (m.find()) {
                double d=Double.parseDouble(m.group(1).replace(',','.'));
                if (d>0 && d<=100) return m.group(1).replace(',','.');
            }
        }
        return "";
    }

    private String card() {
        // Контур вокруг первой кнопки означает выбранную карту.
        boolean outline=false;
        for(int y=x(.365);y<x(.44);y++) {
            int run=0;
            for (int i=x(.09);i<x(.35);i++) {
                if(channel(i,y,8)>120) run++; else run=0;
                if (run>x(.18)) outline=true;
            }
        }
        if (!outline) return "";
        String s=Book.key(crop(.14,.40,x(.42),x(.51),8,100,7));
        return s.contains("карта пэй") ? "Карта Пэй":"";
    }

    // Значок внешней ссылки отделён от названия зазором и ниже прописной буквы.
    private double arrowStart(int cy) {
        int end=0;
        for (int i=x(.74);i>x(.21);i--) {
            boolean ink=false;
            for(int y=Math.max(0,cy-x(.026));y<Math.min(h,cy+x(.026));y++)
                if(channel(i,y,8)>120) { ink=true; break; }
            if (ink && end==0) end=i;
            if (!ink && end>0) {
                if (end-i<x(.02) || end-i>x(.036)) return 0;
                for(int j=i-1;j>=i-x(.017);j--)
                    for(int y=cy-x(.023);y<=cy+x(.023);y++)
                        if (y>=0 && y<h && channel(j,y,8)>120) return 0;
                return (i-x(.007))/(double)w;
            }
        }
        return 0;
    }

    private List<Offer> right() {
        List<Offer> list=new ArrayList<>();
        String card=card();
        String section="";
        int last=0;
        for(int[] band:bands(true)) {
            int cy=(band[0]+band[1])/2;
            int violet=0;
            for(int y=band[0];y<=band[1];y++) for(int i=x(.877);i<x(.935);i++)
                if (channel(i,y,0)-channel(i,y,8)>40) violet++;
            if (violet<Math.max(8,w*w/9000)) continue;
            String value=percent(cy);
            if (value.isEmpty()) continue;
            double cut=arrowStart(cy);
            boolean arrow=cut>0;
            String title=crop(.19,arrow?cut:.74,cy-x(.032),cy+x(.032),8,125,7);
            title=title.replaceAll("^[^а-яА-ЯёЁa-zA-Z0-9$]+|[^а-яА-ЯёЁa-zA-Z0-9+]+$","").trim();
            if (arrow && title.matches("[A-Z ]+")) {
                String narrow=crop(.20,cut,cy-x(.026),cy+x(.026),8,110,7);
                if (narrow.matches("[А-ЯЁ ]+")) title=narrow;
            }
            if (title.matches("^[0-9$]+ [A-Za-z ]+$")) {
                TessBaseAPI original=tess;
                try {
                    tess=latin.get();
                    String alt=crop(.19,arrow?cut:.74,cy-x(.032),cy+x(.032),8,125,7);
                    if (alt.matches("[A-Za-z][A-Za-z0-9 ]+")) title=alt;
                } finally { tess=original; }
            }
            if (title.isEmpty() || !title.matches(".*\\p{L}.*")) continue;
            if (cy-last>x(.245)) {
                String heading=Book.key(crop(.04,.94,Math.max(last+x(.045),cy-x(.33)),cy-x(.055),8,110,6));
                if (heading.contains("такси")) section="Яндекс Такси";
                else if (heading.contains("партн")) section="Партнёр";
                else if (heading.contains("оплат") || heading.contains("кассе")) section="Онлайн и на кассе";
                else section="";
            }
            last=cy;
            Offer o=new Offer();
            o.bank=pay?"Яндекс Пэй":"";
            o.card=card;
            o.category=title;
            o.rate=value;
            if (section.equals("Яндекс Такси")) {
                o.kind="Сервис"; o.category=section+" · "+title;
            } else if (section.equals("Партнёр") || arrow) o.kind="Партнёр";
            else if (section.equals("Онлайн и на кассе")) o.condition=section;
            else if (Book.key(title).startsWith("яндекс ")) o.kind="Сервис";
            if (Book.merchant(o.category)) o.kind="Партнёр";
            if (o.start.isEmpty()) o.start=period.start;
            if (o.end.isEmpty()) o.end=period.end;
            list.add(o);
        }
        return list;
    }

    private List<Offer> left() {
        List<Offer> list=new ArrayList<>();
        int last=-w;
        for (int[] band:bands(false)) {
            int cy=(band[0]+band[1])/2;
            String line=crop(.184,.865,cy-x(.032),cy+x(.032),8,110,7);
            if (line.contains("...") || line.contains("…") || Book.key(line).contains("получить")) continue;
            if (cy-last<x(.09) && !line.contains("%") && line.matches("[а-яё][а-яё -]+")) {
                list.get(list.size()-1).category+=" "+line;
                continue;
            }
            if (!line.matches("^\\d{1,3}([.,]\\d{1,3})?\\s*%\\s*.+")) continue;
            List<Offer> parsed=Parser.parse(line,java.time.LocalDate.now());
            if (parsed.size()!=1) continue;
            Offer o=parsed.get(0);
            if (Book.merchant(o.category)) o.kind="Партнёр";
            if (o.start.isEmpty()) o.start=period.start;
            if (o.end.isEmpty()) o.end=period.end;
            list.add(o);
            last=cy;
        }
        return list;
    }
    List<Offer> parse() {
        if (w<250 || h<w || !(pay || lower.contains("категори") || lower.contains("кэшбэк") || lower.contains("кешбэк")))
            return Collections.emptyList();
        if (pay) return right();
        if (lower.contains("повышенн") || lower.contains("категории в")) {
            int dark=0;
            for (int i=0;i<100;i++) if ((pixels[i*(pixels.length/100)]&255)<100) dark++;
            if (dark>55) return left();
        }
        return Collections.emptyList();
    }
}
