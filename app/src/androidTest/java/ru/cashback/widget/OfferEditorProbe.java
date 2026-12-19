package ru.cashback.widget;

final class OfferEditorProbe {
    static String verify() {
        String[] preset = {"1", "3,0", "7", "10.00", "15"};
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
        return "5 пресетов, дробные ставки, проверка границ и сохранение полей";
    }
}
