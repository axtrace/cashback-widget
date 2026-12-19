package ru.cashback.widget;

import android.content.Context;
import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

final class BrandProbe {
    private BrandProbe() {}

    static String verify(Context context) {
        List<Bitmap> seen=new ArrayList<>();
        check(context,seen,R.drawable.bank_otp,"ОТП Банк","АО «ОТП Банк»","OTP Bank");
        check(context,seen,R.drawable.bank_mkb,"МКБ","Московский кредитный банк (МКБ)","МКБ (ПАО)");
        check(context,seen,R.drawable.bank_tbank,"Т-Банк","Т–БАНК","Тинькофф Банк","Tinkoff");
        check(context,seen,R.drawable.bank_vtb,"ВТБ","Банк ВТБ (ПАО)","VTB");
        check(context,seen,R.drawable.bank_uralsib,"Уралсиб","ПАО «БАНК УРАЛСИБ»","Uralsib");
        check(context,seen,R.drawable.bank_sovcombank,"Совкомбанк","Sovcombank");
        check(context,seen,R.drawable.bank_mts_dengi,"МТС Деньги (ЭКСИ-Банк)","ЭКСИ-Банк","МТС Деньги");
        check(context,seen,R.drawable.bank_gazprombank,"Газпромбанк","Банк ГПБ (АО)","Gazprombank");
        check(context,seen,R.drawable.bank_psb,"ПСБ","Промсвязьбанк","PSB");
        check(context,seen,R.drawable.bank_alfabank,"Альфа-Банк"," Альфа   Банк ","Alfa Bank");
        check(context,seen,R.drawable.bank_rocketbank,"Рокетбанк","Rocket Bank");
        check(context,seen,R.drawable.bank_ozon,"Ozon Банк","Озон Банк","Ozon Bank");
        check(context,seen,R.drawable.bank_sber,"Сбербанк","Сбер","Сбербанк России","СберБанк России",
                "СберКарта","Sber","SberBank","ПАО «Сбербанк»");
        check(context,seen,R.drawable.bank_yandex,"Яндекс Банк","Яндекс Пэй","Карта Яндекс Пэй","Yandex Pay");

        for (String bank:new String[]{"МТС Банк","ВБ Банк","Банк Север","СберЗдоровье","Альфа-Банк Плюс"}) {
            if (BankIcon.resourceFor(bank)!=0) throw new AssertionError("Неверно выбран логотип для "+bank);
            Bitmap generated=BankIcon.of(context,bank);
            validBitmap(generated,bank);
            if (!generated.sameAs(BankIcon.of(context,bank))) throw new AssertionError("Нестабильный значок для "+bank);
            for (Bitmap known:seen) if (known.sameAs(generated)) throw new AssertionError("Чужой логотип для "+bank);
        }
        return "14 distinct local bank logos, name variants and generated fallback OK";
    }

    private static void check(Context context,List<Bitmap> seen,int resource,String... names) {
        Bitmap sample=BankIcon.of(context,names[0]);
        validBitmap(sample,names[0]);
        for (String bank:names) {
            if (BankIcon.resourceFor(bank)!=resource || !sample.sameAs(BankIcon.of(context,bank)))
                throw new AssertionError("Неверный логотип для "+bank);
        }
        for (Bitmap logo:seen) if (logo.sameAs(sample)) throw new AssertionError("Повтор логотипа для "+names[0]);
        seen.add(sample);
    }

    private static void validBitmap(Bitmap bitmap,String bank) {
        if (bitmap.getWidth()!=96 || bitmap.getHeight()!=96 || bitmap.getPixel(0,0)!=0
                || (bitmap.getPixel(48,48)>>>24)!=255) throw new AssertionError("Значок не отрисован для "+bank);
    }
}
