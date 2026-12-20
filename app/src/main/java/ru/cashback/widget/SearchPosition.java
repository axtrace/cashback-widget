package ru.cashback.widget;

/** Координаты в пикселях относительно видимой области рабочего стола. */
final class SearchPosition {
    enum Anchor { SEARCH, MENU, EMPTY }

    final int left, top, width;
    final boolean preview;

    private SearchPosition(int x,int y,int width,boolean preview) {
        this.left=x;
        this.top=y;
        this.width=width;
        this.preview=preview;
    }

    static SearchPosition place(float density,int width,int height,int widgetDp,Anchor kind,
                                int x,int y,int w,int h) {
        int pad=Math.round(6*density);
        int bar=Math.round(48*density);
        int maxWidth=Math.max(1,width-2*pad);
        int widget=Math.round(widgetDp*density);
        int center=width/2, top=pad;
        boolean anchored=w>0 && h>0 && x<width && x+w>0 && y+h>0;
        if (anchored) {
            if (kind==Anchor.EMPTY && Math.abs(w-widget)<50*density) {
                // До пустого списка идут отступ, вкладки, запрос и разделитель.
                center=x+w/2;
                top=y-Math.round(86*density);
            } else if (w>84*density || h>76*density) {
                // Некоторые лаунчеры возвращают границы всего виджета.
                widget=w;
                center=x+w/2;
                top=y;
            } else {
                // От правой границы кнопки до края панели: отступ и соседние кнопки.
                int after=widgetDp<210?7:14;
                if (kind==Anchor.SEARCH) after+=widgetDp<210?38:76;
                center=x+w+Math.round(after*density)-widget/2;
                top=y+h/2-bar/2;
            }
        }
        int size=Math.min(maxWidth,Math.max(Math.round(230*density),widget));
        // Если клавиатура закрывает реальные результаты, показываем первую строку над ней.
        boolean preview=(!anchored || top+bar+Math.round(40*density)>height-pad)
                && height>=bar+Math.round(34*density)+2*pad;
        int space=bar+(preview?Math.round(34*density):0);
        return new SearchPosition(clamp(center-size/2,pad,width-size-pad),
                clamp(top,0,height-space-pad),size,preview);
    }

    private static int clamp(int x,int lo,int hi) {
        return Math.max(lo,Math.min(x,hi));
    }
}
