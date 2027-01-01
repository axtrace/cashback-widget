package ru.cashback.widget;

import android.graphics.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.util.*;

/** Распознавание списков с логотипами в светлой и тёмной темах.
 * Ищем строки по пикселям, не связываем позиции с конкретными категориями. */
final class Columns {
    private TessBaseAPI tess;
    private final java.util.function.Supplier<TessBaseAPI> latin;
    private final int w,h;
    private final int[] pixels;

    private final String lower;
    private final boolean pay, light;
    private final String cards, bank;
    private final Offer period;
    Columns(TessBaseAPI tess,Bitmap b,String text,java.util.function.Supplier<TessBaseAPI> latin) {
        this.latin=latin;
        this.tess=tess;
        w=b.getWidth(); h=b.getHeight();
        pixels=new int[w*h];
        b.getPixels(pixels,0,w,0,0,w,h);

        lower=Book.key(text).replaceAll("\\s+"," ");
        int bright=0;
        for(int i=0;i<100;i++) if(channel(i*w/100,(i*37%100)*h/100,8)>185) bright++;
        light=bright>55;
        cards=Parser.columnCard(text);
        bank=Parser.columnBank(text);
        boolean heading=Parser.payHeader(lower);
        if (!heading && h>w && w>=250 && cards!=null && !Parser.blackPlatinum(cards))
            heading=Parser.payHeader(crop(.22,.79,x(.105),x(.26),8,110,7));
        pay=heading;
        period=Parser.headerMonth(text,java.time.LocalDate.now());
    }

    private boolean violet(int i,int y) {
        int b=channel(i,y,0);
        return b>110 && b-channel(i,y,8)>38 && (!light || b-channel(i,y,16)>18);
    }

    private int ink(int i,int y,int shift) {
        int v=channel(i,y,shift);
        return light ? 255-v : v;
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
                if (right ? (light?violet(i,y):b>115 && (b-g>36 || g>145)) : ink(i,y,8)>105) count++;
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
            int v=255-Math.min(255,ink(l+i,top+j,shift)*gain/100);
            values[j*width+i]=Color.rgb(v,v,v);
        }
        Bitmap b=Bitmap.createBitmap(values,width,height,Bitmap.Config.ARGB_8888);
        if (left>.72) {
            int pad=Math.max(3,x(.014));
            Bitmap framed=Bitmap.createBitmap(width+2*pad,height,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(framed);
            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(b,pad,0,null);
            b.recycle();
            b=framed;
            width=b.getWidth();
        }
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

    private boolean percent(int cy,Offer draft) {
        double start=.85;
        // Отделяем круглую метку от числа по вертикальному зазору.
        int first=-1;
        for (int i=x(.74);i<x(.88);i++) {
            boolean colored=false;
            for(int y=Math.max(0,cy-x(.02));y<=Math.min(h-1,cy+x(.02));y++)
                if(light ? channel(i,y,8)<180 : violet(i,y)) {colored=true;break;}
            if (colored && first<0) first=i;
            if (!colored && first>=0) {
                if (i-first>=x(.034) && i-first<=x(.052)) {
                    start=(i+x(.006)+.5)/(double)w;
                    break;
                }
                first=-1;
            }
        }
        for (int shift:light?new int[]{8,16}:new int[]{0,8,16}) {
            String s=crop(start,light?.961:.953,cy-x(light?.031:.036),cy+x(light?.031:.036),shift,light?135:160,7);
            String value=Parser.columnRate(s);
            if (!value.isEmpty()) {
                draft.rate=value;
                return true;
            }
            // Не подменяем разорванные числа и несколько ставок другим чтением.
            if (s.matches("[\\d+−–—/.,%\\s\\-]*\\d[\\d+−–—/.,%\\s\\-]*%")) {
                draft.rateWarning=s;
                return true;
            }
            if (s.indexOf('%')!=s.lastIndexOf('%')) return false;
        }
        return false;
    }

    private String card() {
        // Контур вокруг первой кнопки означает выбранную карту.
        boolean outline=false;
        for(int y=x(.365);y<x(.44);y++) {
            int run=0;
            for (int i=x(.09);i<x(.35);i++) {
                if(ink(i,y,8)>120) run++; else run=0;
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
                if(ink(i,y,8)>90) { ink=true; break; }
            if (ink && end==0) end=i;
            if (!ink && end>0) {
                if (end-i<x(.017) || end-i>x(.038)) return 0;
                for(int j=i-1;j>=i-x(.014);j--)
                    for(int y=cy-x(.023);y<=cy+x(.023);y++)
                        if (y>=0 && y<h && ink(j,y,8)>120) return 0;
                return (i-x(.007))/(double)w;
            }
        }
        return 0;
    }

    // Tesseract иногда склеивает прописные слова. Проверяем каждую половину
    // отдельно и возвращаем пробел только при точном совпадении всех букв.
    private String spaced(String title,int cy,double cut) {
        if (!title.matches("[А-ЯЁA-Z]{5,}")) return title;
        int previous=-1;
        for (int i=x(.20);i<x(cut);i++) {
            boolean marked=false;
            for(int y=Math.max(0,cy-x(.023));y<Math.min(h,cy+x(.023));y++)
                if (ink(i,y,8)>90) {marked=true;break;}
            if (!marked) continue;
            if (previous>0 && i-previous>=x(.016)) {
                double gap=(i+previous)/(2.0*w);
                String a=crop(.19,gap,cy-x(.032),cy+x(.032),8,125,7);
                String b=crop(gap,cut,cy-x(.032),cy+x(.032),8,125,7);
                if (a.length()>1 && b.length()>1 && title.equals(a+b)) return a+" "+b;
            }
            previous=i;
        }
        return title;
    }

    private List<Offer> right() {
        List<Offer> list=new ArrayList<>();
        String card=!cards.isEmpty()?cards:light?"":card();
        String section="";
        int last=0;
        for(int[] band:bands(true)) {
            int cy=(band[0]+band[1])/2;
            int violet=0;
            for(int y=band[0];y<=band[1];y++) for(int i=x(.877);i<x(.935);i++)
                if (violet(i,y)) violet++;
            if (violet<Math.max(8,w*w/9000)) continue;
            Offer o=new Offer();
            if (!percent(cy,o)) continue;
            double cut=arrowStart(cy);
            boolean arrow=cut>0;
            String title=crop(.19,arrow?cut:.765,cy-x(.032),cy+x(.032),8,125,7);
            title=title.replaceAll("^[^а-яА-ЯёЁa-zA-Z0-9$]+|[^а-яА-ЯёЁa-zA-Z0-9+]+$","").trim();
            if (arrow && title.matches("[A-Z ]+")) {
                String narrow=crop(.20,cut,cy-x(.026),cy+x(.026),8,110,7);
                if (narrow.matches("[А-ЯЁ ]+")) title=narrow;
            }
            if (title.matches("^[0-9$]+ [A-Za-z ]+$")) {
                TessBaseAPI original=tess;
                try {
                    tess=latin.get();
                    String alt=crop(.19,arrow?cut:.765,cy-x(.032),cy+x(.032),8,125,7);
                    if (alt.matches("[A-Za-z][A-Za-z0-9 ]+")) title=alt;
                } finally { tess=original; }
            }
            // У нижней границы системная панель иногда прерывает поиск стрелки.
            // Отбрасываем одиночную букву лишь при подтверждении отдельным чтением.
            if (!arrow && h-cy<x(.07) && title.matches(".+ [a-zA-Zа-яА-Я]")) {
                String candidate=title.substring(0,title.length()-2);
                if (Book.merchant(candidate)) {
                    String narrow=crop(.19,.765,cy-x(.026),cy+x(.021),8,110,7);
                    if (narrow.startsWith(candidate+" ") || narrow.equals(candidate)) title=candidate;
                }
            }
            if (arrow) title=spaced(title,cy,cut);
            if (title.length()<2 || Parser.decoration(title) || !title.matches(".*\\p{L}.*") || Parser.service(title) || title.contains("%")) continue;
            if (cy-last>x(.245)) {
                String heading=Book.key(crop(.04,.94,Math.max(last+x(.045),cy-x(.33)),cy-x(.055),8,110,6));
                if (heading.contains("такси")) section="Яндекс Такси";
                else if (heading.contains("партн")) section="Партнёр";
                else if (heading.contains("оплат") || heading.contains("кассе")) section="Онлайн и на кассе";
                else section="";
            }
            last=cy;
            o.bank=pay?"Яндекс Пэй":"";
            o.card=card;
            o.program="Свои плюсы";
            o.category=title;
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

    // Отрезаем отдельную правую кнопку после широкого пробела в строке.
    private double textEnd(int cy) {
        int last=-1;
        for(int i=x(.19);i<x(.865);i++) {
            boolean printed=false;
            for(int j=Math.max(0,cy-x(.029));j<Math.min(h,cy+x(.029));j++)
                if(ink(i,j,8)>85) { printed=true;break; }
            if (!printed) continue;
            if (last>x(.30) && i-last>x(.075)) return (last+x(.018))/(double)w;
            last=i;
        }
        return .865;
    }

    private List<Offer> left() {
        List<Offer> list=new ArrayList<>();
        int last=-w;
        for (int[] band:bands(false)) {
            int cy=(band[0]+band[1])/2;
            double end=light?textEnd(cy):.865;
            String line=crop(.18,end,cy-x(.029),cy+x(.029),8,110,7);
            if (Parser.truncated(line) || Parser.service(line)) continue;
            if (cy-last<x(.09) && !line.contains("%") && Parser.continuation(line)) {
                list.get(list.size()-1).category+=" "+line;
                continue;
            }
            if (!line.matches("^[+−–—/.,\\d\\- ]+%\\s*.+")) continue;
            List<Offer> parsed=Parser.parseOcr(line,java.time.LocalDate.now());
            if (parsed.size()!=1) continue;
            Offer o=parsed.get(0);
            if (Book.merchant(o.category)) o.kind="Партнёр";
            o.bank=bank;
            if (!cards.isEmpty() && !pay) {
                o.card=cards;
                if (bank.isEmpty() && Parser.blackPlatinum(cards)) o.bank="Т-Банк";
            }
            if (o.start.isEmpty()) o.start=period.start;
            if (o.end.isEmpty()) o.end=period.end;
            list.add(o);
            last=cy;
        }
        return list;
    }
    List<Offer> parse() {
        if (cards==null || bank==null || w<250 || h<w || !(pay || lower.contains("категори") || lower.contains("кэшбэк") || lower.contains("кешбэк")))
            return Collections.emptyList();
        if (pay) return right();
        if(light && (lower.contains("категории в") || !cards.isEmpty() || lower.contains("повышенн"))) return left();
        if (lower.contains("повышенн") || lower.contains("категории в")) {
            int dark=0;
            for (int i=0;i<100;i++) if ((pixels[i*(pixels.length/100)]&255)<100) dark++;
            if (dark>55) return left();
        }
        return Collections.emptyList();
    }
}
