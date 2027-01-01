package ru.cashback.widget;

import android.app.Instrumentation;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

/** Проверяет переход от текста к форме без доступа к фотографиям и хранилищу. */
final class OcrDraftProbe {
    private static TextView find(View v,String value) {
        if (v instanceof TextView && value.contentEquals(((TextView)v).getText())) return (TextView)v;
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for (int i=0;i<group.getChildCount();i++) {
                TextView found=find(group.getChildAt(i),value);
                if (found!=null) return found;
            }
        }
        return null;
    }

    static String verify(Instrumentation test) {
        Reader.Page page=new Reader.Page("о 5% Аптеки ?\nо 7% Спорттовры ?\n3% Транспорт только онлайн");
        if (page.drafts.size()!=3) throw new AssertionError("Проверка строк OCR");
        Offer first=page.drafts.get(0), second=page.drafts.get(1), third=page.drafts.get(2);
        if (!"Аптеки".equals(first.category) || !first.bank.isEmpty() || !first.condition.isEmpty()
                || !"Спорттовары".equals(second.category) || !"7".equals(second.rate)
                || !"только онлайн".equals(third.condition)) throw new AssertionError("Разбор текста");
        AtomicReference<Throwable> error=new AtomicReference<>();
        test.runOnMainSync(()->{
            try {
                Offer unsure=new Reader.Page("1 5% Аптеки").drafts.get(0);
                if (!unsure.rate.isEmpty() || unsure.rateWarning.isEmpty()) throw new AssertionError("Неясная ставка");
                DraftRow check=new DraftRow(test.getTargetContext(),unsure,Arrays.asList("Банк"),page.drafts,()->{},null);
                TextView warning=find(check,"Проверьте процент · 1 5%");
                if (warning==null || warning.getVisibility()!=View.VISIBLE) throw new AssertionError("Нет предупреждения");
                EditText rate=(EditText)((ViewGroup)check.getChildAt(0)).getChildAt(1);
                rate.setText("1,5");
                if (!"1,5".equals(unsure.rate) || warning.getVisibility()!=View.GONE) throw new AssertionError("Ручная ставка");
                rate.setText("");
                if (warning.getVisibility()!=View.VISIBLE) throw new AssertionError("Повторная очистка");
                DraftRow row=new DraftRow(test.getTargetContext(),second,Arrays.asList("Банк"),page.drafts,()->{},null);
                TextView undo=find(row,"Вернуть «Спорттовры»");
                if (undo==null || !undo.performClick() || undo.getVisibility()!=View.GONE
                        || !"Спорттовры".equals(second.category) || !second.ocrOriginal.isEmpty())
                    throw new AssertionError("Отмена исправления");
                EditText title=(EditText)find(row,"Спорттовры");
                title.setText("Моя категория");
                if (!"Моя категория".equals(second.category) || !"7".equals(second.rate))
                    throw new AssertionError("Ручной ввод после отмены");
            } catch (RuntimeException | AssertionError ex) {error.set(ex);}
        });
        if (error.get()!=null) throw new AssertionError(error.get());
        return "OCR noise, dictionary, undo, manual title OK";
    }
}
