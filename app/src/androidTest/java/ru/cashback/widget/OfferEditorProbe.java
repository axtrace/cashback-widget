package ru.cashback.widget;

import android.app.*;
import android.content.Intent;
import android.widget.Button;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

final class OfferEditorProbe {
    // Открываем настоящую форму, но вместо сохранения перехватываем проверенный черновик.
    static void clickFive(Instrumentation test) {
        Activity activity=test.startActivitySync(new Intent(test.getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        AtomicReference<Throwable> error=new AtomicReference<>();
        AtomicReference<Offer> result=new AtomicReference<>();
        test.runOnMainSync(()->{
            try {
                Offer draft=new Offer();
                draft.bank="Север";
                draft.category="Книги";
                draft.condition="только онлайн";
                draft.rate="2.75";
                java.lang.reflect.Constructor<OfferEditor> ctor=OfferEditor.class.getDeclaredConstructor(
                        Activity.class,List.class,Offer.class,Consumer.class);
                ctor.setAccessible(true);
                OfferEditor editor=ctor.newInstance(activity,Collections.emptyList(),draft,(Consumer<Offer>)result::set);
                java.lang.reflect.Method open=OfferEditor.class.getDeclaredMethod("show");
                open.setAccessible(true);
                open.invoke(editor);
                java.lang.reflect.Field field=OfferEditor.class.getDeclaredField("dialog");
                field.setAccessible(true);
                AlertDialog dialog=(AlertDialog)field.get(editor);
                try {
                    field=OfferEditor.class.getDeclaredField("rates");
                    field.setAccessible(true);
                    Button[] buttons=(Button[])field.get(editor);
                    String[] expected={"1%","3%","5%","7%","10%","15%","Свой"};
                    if (buttons.length!=expected.length || !buttons[6].isSelected()) throw new AssertionError("Своя ставка");
                    for (int i=0;i<expected.length;i++)
                        if (!expected[i].contentEquals(buttons[i].getText())) throw new AssertionError("Порядок кнопок");
                    if (!buttons[2].performClick() || !buttons[2].isSelected()) throw new AssertionError("Выбор 5%");
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                    Offer value=result.get();
                    if (value==null || !"5".equals(value.rate) || !"2.75".equals(draft.rate)
                            || !"только онлайн".equals(value.condition)) throw new AssertionError("Подтверждение 5%");
                } finally { dialog.dismiss(); }
            } catch (Exception | AssertionError ex) {error.set(ex);}
            finally {activity.finish();}
        });
        if (error.get()!=null) throw new AssertionError(error.get());
    }
    static String verify() {
        String[] preset = {"1", "3,0", "5,00", "7", "10.00", "15"};
        for (int i = 0; i < preset.length; i++) {
            if (OfferEditor.initialChoice(preset[i]) != i) throw new AssertionError("Пресет " + preset[i]);
        }
        if (OfferEditor.initialChoice("") != -1) throw new AssertionError("Ставка не задана");
        for (String custom : new String[]{"2,5", "1.001", "12", "100"}) {
            if (OfferEditor.initialChoice(custom) != preset.length) throw new AssertionError("Своя ставка " + custom);
        }

        Offer draft = new Offer();
        draft.category = "Книги";
        draft.bank = "Север";
        draft.rate = "2,5";
        draft.kind = "Партнёр";
        draft.card = "Мир 6543";
        draft.start = "01.12.2026";
        draft.end = "31.12.2026";
        draft.condition = "До 600 ₽";
        Offer checked = OfferEditor.validated(draft);
        if (!"Книги".equals(checked.category) || !"Север".equals(checked.bank) || !"2.5".equals(checked.rate)
                || !"Партнёр".equals(checked.kind) || !"Мир 6543".equals(checked.card)
                || !"2026-12-01".equals(checked.start) || !"2026-12-31".equals(checked.end)
                || !"До 600 ₽".equals(checked.condition) || !"2,5".equals(draft.rate))
            throw new AssertionError("Ставка, поля предложения или исходный черновик изменились");
        for (String invalid : new String[]{"0", "101", "2,0001", "2,3,4"}) {
            draft.rate = invalid;
            try {
                OfferEditor.validated(draft);
                throw new AssertionError("Некорректная ставка принята: " + invalid);
            } catch (IllegalArgumentException expected) { }
        }
        return "6 пресетов, дробные ставки, проверка границ и сохранение полей";
    }
}
