package ru.cashback.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import java.util.Locale;
import java.util.regex.Pattern;

/** Изображения из ресурсов APK и инициалы для остальных банков. */
final class BankIcon {
    private static final Pattern LEGAL_FORM=Pattern.compile("^(?:пао|ао|ооо)\\s+|\\s*\\((?:пао|ао|ооо)\\)$");
    private static final Pattern NON_ALPHANUMERIC=Pattern.compile("[^\\p{L}\\p{Nd}]");
    private static final int[] COLORS={0xff5b60da,0xffd73269,0xff006e91,0xff147747,
            0xffb94a20,0xff8c46bc,0xff315cca,0xff146969};

    private BankIcon() {}

    static int resourceFor(String bank) { return resourceForKey(key(bank)); }

    private static String key(String bank) {
        String name=LEGAL_FORM.matcher(Book.key(bank)).replaceAll("");
        return NON_ALPHANUMERIC.matcher(name).replaceAll("");
    }

    private static int resourceForKey(String name) {
        switch (name) {
            case "отп": case "отпбанк": case "банкотп": case "otp": case "otpbank":
                return R.drawable.bank_otp;
            case "мкб": case "московскийкредитныйбанк": case "московскийкредитныйбанкмкб": case "mkb":
                return R.drawable.bank_mkb;
            case "тбанк": case "tbank": case "тинькофф": case "тинькоффбанк": case "tinkoff": case "tinkoffbank":
                return R.drawable.bank_tbank;
            case "втб": case "банквтб": case "втб24": case "vtb": case "vtb24":
                return R.drawable.bank_vtb;
            case "уралсиб": case "банкуралсиб": case "uralsib": case "uralsibbank":
                return R.drawable.bank_uralsib;
            case "совкомбанк": case "совком": case "sovcombank": case "sovkombank":
                return R.drawable.bank_sovcombank;
            case "мтсденьги": case "мтсденьгиэксибанк": case "эксибанк": case "mtsdengi": case "mtsmoney":
                return R.drawable.bank_mts_dengi;
            case "газпромбанк": case "гпб": case "банкгпб": case "gazprombank":
                return R.drawable.bank_gazprombank;
            case "псб": case "банкпсб": case "промсвязьбанк": case "psb": case "promsvyazbank":
                return R.drawable.bank_psb;
            case "альфабанк": case "альфа": case "alfabank": case "alfa":
                return R.drawable.bank_alfabank;
            case "рокетбанк": case "рокет": case "rocketbank": case "rocket":
                return R.drawable.bank_rocketbank;
            case "озонбанк": case "ozonбанк": case "ozonbank": case "озон": case "ozon":
            case "экомбанк": case "ecombank":
                return R.drawable.bank_ozon;
            case "сбер": case "сбербанк": case "сберкарта": case "сбербанкроссии": case "sber": case "sberbank":
                return R.drawable.bank_sber;
            case "яндекс": case "яндексбанк": case "яндекспэй": case "яндекспей": case "картаяндекспэй":
            case "картапэй": case "yandexpay": case "yandexbank": case "япэй":
                return R.drawable.bank_yandex;
            default: return 0;
        }
    }

    static Bitmap of(Context context,String bank) {
        Bitmap image=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        String id=key(bank);
        int resource=resourceForKey(id);
        if (resource!=0) drawLogo(context,canvas,paint,resource);
        else drawInitials(canvas,paint,bank,id);
        return image;
    }

    private static void drawLogo(Context context,Canvas canvas,Paint paint,int resource) {
        // Светлая подложка сохраняет контраст прозрачных логотипов на тёмном виджете.
        paint.setColor(0xfff6f7fb);
        canvas.drawRoundRect(6,6,90,90,18,18,paint);
        Path frame=new Path();
        frame.addRoundRect(6,6,90,90,18,18,Path.Direction.CW);
        int level=canvas.save();
        canvas.clipPath(frame);
        Drawable logo=context.getDrawable(resource);
        logo.setFilterBitmap(true);
        if (resource==R.drawable.bank_sber) {
            // Прямоугольный знак на белом фоне вписываем без растяжения.
            canvas.drawColor(Color.WHITE);
            int w=logo.getIntrinsicWidth(), h=logo.getIntrinsicHeight();
            float scale=84f/Math.max(w,h);
            canvas.translate(48-w*scale/2,48-h*scale/2);
            canvas.scale(scale,scale);
            logo.setBounds(0,0,w,h);
        } else {
            logo.setBounds(6,6,90,90);
        }
        logo.draw(canvas);
        canvas.restoreToCount(level);
    }

    private static void drawInitials(Canvas canvas,Paint paint,String bank,String id) {
        String[] parts=Book.key(bank).split("[\\s-]+");
        String symbol=parts.length==0?"":initial(parts[0]);
        if (parts.length>1 && !parts[1].equals("банк")) symbol+=initial(parts[1]);
        paint.setColor(COLORS[Math.floorMod(id.hashCode(),COLORS.length)]);
        canvas.drawRoundRect(6,6,90,90,22,22,paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextSize(symbol.length()==1?57:symbol.length()==2?40:32);
        canvas.drawText(symbol,48,48-(paint.ascent()+paint.descent())/2,paint);
    }

    private static String initial(String word) {
        return word.isEmpty()?"":word.substring(0,word.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
    }
}
