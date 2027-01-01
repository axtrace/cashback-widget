package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.util.StateSet;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class OfferEditor {
    private static final int BACK = 0xff101b2b, PANEL = 0xff192b40, INK = 0xfff4f7fb,
            MUTED = 0xffb9c9d9, ACCENT = 0xff83e4c0, BORDER = 0xff38506b, ERROR = 0xffffacaf;
    private static final int TEXT_INPUT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    private static final String[] PRESETS = {"1", "3", "5", "7", "10", "15"};
    private static final int CUSTOM = PRESETS.length;

    static void show(Activity activity, List<Offer> saved, Offer original, Consumer<Offer> apply) {
        new OfferEditor(activity, saved, original, apply).show();
    }

    private final AlertDialog dialog;
    private final Context context;
    private final Offer original;
    private final Consumer<Offer> apply;
    private final AutoCompleteTextView category, bank;
    private final EditText customRate, card, from, to, condition;
    private final View customField;
    private final Spinner kind;
    private final LinearLayout details;
    private final TextView error;
    private final Button[] rates = new Button[PRESETS.length + 1];
    private final Button more;
    private int rateChoice;

    private OfferEditor(Activity activity, List<Offer> saved, Offer original, Consumer<Offer> apply) {
        this.original = original;
        this.apply = apply;
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert);
        context = builder.getContext();
        ScrollView scroll = new ScrollView(context);
        scroll.setClipToPadding(false);

        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), dp(12));
        scroll.addView(form, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        boolean blank = original.category.isEmpty() && original.bank.isEmpty() && original.rate.isEmpty();
        TextView heading = text(blank ? "Добавить предложение" : "Изменить предложение", 21, INK, true);
        heading.setPadding(dp(20), dp(16), dp(20), dp(9));
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);

        category = autocomplete(form, "Категория", original.category, "Например, Супермаркеты",
                new CategorySuggestions(context));
        bank = autocomplete(form, "Банк", original.bank, "Выберите или введите название",
                BankNames.adapter(context, saved));

        LinearLayout rateBlock = column();
        form.addView(rateBlock);
        TextView rateLabel = text("Кэшбэк, %", 13, MUTED, true);
        rateLabel.setPadding(0, dp(8), 0, 0);
        rateBlock.addView(rateLabel);
        for (int first = 0; first < rates.length; first += 3) {
            LinearLayout row = new LinearLayout(context);
            rateBlock.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            for (int i = first; i < Math.min(first + 3, rates.length); i++) {
                int choice = i;
                Button rate = button(i == CUSTOM ? "Свой" : PRESETS[i]+"%", false);
                if (i == CUSTOM) rate.setContentDescription("Свой процент");
                rate.setOnClickListener(v -> chooseRate(choice, true));
                LinearLayout.LayoutParams width = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
                width.topMargin = dp(4);
                if (i != first) width.leftMargin = dp(5);
                row.addView(rate, width);
                rates[i] = rate;
            }
        }
        LinearLayout custom = column();
        rateBlock.addView(custom);
        customField = custom;
        int initial = initialChoice(original.rate);
        customRate = edit(custom, "Свой процент", initial == CUSTOM ? original.rate.replace('.', ',') : "",
                "Например, 2,5", false);
        customRate.setKeyListener(DigitsKeyListener.getInstance("0123456789,."));
        customRate.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        customRate.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        chooseRate(initial, false);

        more = button("", true);
        LinearLayout.LayoutParams moreSize = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        moreSize.topMargin = dp(9);
        form.addView(more, moreSize);
        details = column();
        details.setPadding(dp(10), 0, dp(10), dp(10));
        details.setBackground(shape(PANEL, 14, 0));
        form.addView(details, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        toggleDetails(false);

        card = edit(details, "Карта", original.card, "Название или последние 4 цифры", false);
        from = edit(details, "С какого дня", Book.show(original.start), "ДД.ММ или ДД.ММ.ГГГГ", false);
        to = edit(details, "По какой день включительно", Book.show(original.end), "ДД.ММ или ДД.ММ.ГГГГ", false);
        kind = kind(details, original.kind);
        condition = edit(details, "Особые условия", original.condition, "Лимит, способ оплаты или магазин", true);
        more.setOnClickListener(v -> {
            boolean expanded = details.getVisibility() != View.VISIBLE;
            toggleDetails(expanded);
            if (expanded) card.post(() -> reveal(card));
        });

        error = text("", 14, ERROR, true);
        error.setVisibility(View.GONE);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setPadding(0, dp(9), 0, dp(2));
        form.addView(error);

        dialog = builder.setCustomTitle(heading).setView(scroll)
                .setPositiveButton("Готово", null).setNegativeButton("Отмена", null).create();
    }

    private void show() {
        Window window = dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        window.setBackgroundDrawable(new InsetDrawable(shape(BACK, 22, 0), dp(12)));
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setAllCaps(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(MUTED);
        Button done = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        done.setAllCaps(false);
        done.setTextColor(ACCENT);
        done.setOnClickListener(v -> confirm());
    }

    private void confirm() {
        Offer draft = original.copy();
        draft.category = category.getText().toString();
        draft.bank = bank.getText().toString();
        if (!Book.key(original.bank).equals(Book.key(draft.bank))) draft.program="";
        draft.rate = rateChoice == CUSTOM ? customRate.getText().toString()
                : rateChoice >= 0 ? PRESETS[rateChoice] : "";
        draft.card = card.getText().toString();
        draft.start = from.getText().toString();
        draft.end = to.getText().toString();
        draft.kind = (String) kind.getSelectedItem();
        draft.condition = condition.getText().toString();
        Offer value;
        try {
            value = validated(draft);
        } catch (IllegalArgumentException ex) {
            error.setText(ex.getMessage());
            error.setVisibility(View.VISIBLE);
            error.post(() -> reveal(error));
            return;
        }
        dialog.dismiss();
        apply.accept(value);
    }

    static Offer validated(Offer draft) {
        Offer value = Book.validated(draft);
        if (!value.end.isEmpty()) value.condition = value.condition.replaceFirst("(?: · )?В [а-яё]+ · уточните год$", "");
        return value;
    }

    static int initialChoice(String rate) {
        if (rate.isEmpty()) return -1;
        try {
            String canonical = new java.math.BigDecimal(rate.replace(',', '.')).stripTrailingZeros().toPlainString();
            int preset = Arrays.asList(PRESETS).indexOf(canonical);
            return preset >= 0 ? preset : CUSTOM;
        } catch (NumberFormatException ignored) {
            return CUSTOM;
        }
    }

    private void chooseRate(int choice, boolean user) {
        rateChoice = choice;
        for (int i = 0; i < rates.length; i++) {
            boolean selected = i == choice;
            rates[i].setSelected(selected);
            rates[i].setTextColor(selected ? BACK : INK);
            rates[i].setBackground(touch(selected ? ACCENT : PANEL, 12, selected ? 0 : BORDER));
        }
        if (choice != CUSTOM && customRate.hasFocus()) hideKeyboard(customRate);
        customField.setVisibility(choice == CUSTOM ? View.VISIBLE : View.GONE);
        if (choice == CUSTOM && user) {
            customRate.requestFocus();
            customRate.setSelection(customRate.length());
            customRate.post(() -> {
                reveal(customRate);
                context.getSystemService(InputMethodManager.class).showSoftInput(customRate, InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    private void toggleDetails(boolean expanded) {
        if (!expanded && details.hasFocus()) {
            View focused = details.findFocus();
            if (focused != null) hideKeyboard(focused);
        }
        details.setVisibility(expanded ? View.VISIBLE : View.GONE);
        more.setText(expanded ? "Карта, даты, тип и условия  ▴" : "Карта, даты, тип и условия  ▾");
        if (Build.VERSION.SDK_INT >= 30) more.setStateDescription(expanded ? "Развёрнуто" : "Свёрнуто");
    }

    private void hideKeyboard(View input) {
        context.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    private static void reveal(View view) {
        view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), false);
    }

    private AutoCompleteTextView autocomplete(LinearLayout parent, String title, String value, String hint,
                                              ArrayAdapter<String> suggestions) {
        AutoCompleteTextView input = new AutoCompleteTextView(context) {
            @Override public boolean enoughToFilter() { return true; }
        };
        setupInput(parent, input, title, value, hint, false);
        input.setDropDownBackgroundDrawable(shape(PANEL, 12, BORDER));
        input.setAdapter(suggestions);
        input.setOnClickListener(v -> {
            if (input.isPopupShowing()) return;
            String query = input.getText().toString();
            suggestions.getFilter().filter(query, count -> {
                if (count > 0 && input.hasFocus() && input.hasWindowFocus() && query.contentEquals(input.getText()))
                    input.showDropDown();
            });
        });
        return input;
    }

    private EditText edit(LinearLayout parent, String title, String value, String hint, boolean multiline) {
        EditText input = new EditText(context);
        setupInput(parent, input, title, value, hint, multiline);
        return input;
    }

    private void setupInput(LinearLayout parent, EditText input, String title, String value, String hint,
                            boolean multiline) {
        label(parent, title, input);
        input.setInputType(multiline ? TEXT_INPUT | InputType.TYPE_TEXT_FLAG_MULTI_LINE : TEXT_INPUT);
        input.setSingleLine(!multiline);
        if (multiline) input.setMaxLines(5);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setTextSize(16);
        input.setText(value);
        input.setHint(hint);
        input.setMinHeight(dp(48));
        input.setPadding(dp(11), dp(7), dp(11), dp(7));
        StateListDrawable outline = new StateListDrawable();
        outline.addState(new int[] {android.R.attr.state_focused}, shape(PANEL, 11, ACCENT));
        outline.addState(StateSet.WILD_CARD, shape(PANEL, 11, BORDER));
        input.setBackground(outline);
        parent.addView(input, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private Spinner kind(LinearLayout parent, String value) {
        List<String> kinds = new ArrayList<>(Arrays.asList("Категория", "Партнёр", "Сервис"));
        if (!value.isEmpty() && !kinds.contains(value)) kinds.add(value);
        Spinner input = new Spinner(context, Spinner.MODE_DROPDOWN);
        label(parent, "Тип предложения", input);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, kinds);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        input.setAdapter(adapter);
        input.setSelection(Math.max(0, kinds.indexOf(value)));
        input.setMinimumHeight(dp(48));
        input.setPopupBackgroundDrawable(shape(PANEL, 11, BORDER));
        parent.addView(input, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return input;
    }

    private void label(LinearLayout parent, String title, View input) {
        TextView label = text(title, 13, MUTED, true);
        label.setPadding(0, dp(7), 0, dp(3));
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        parent.addView(label);
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return view;
    }

    private Button button(String value, boolean left) {
        Button view = new Button(context);
        view.setAllCaps(false);
        view.setMinimumWidth(0);
        view.setMinWidth(0);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setPadding(dp(left ? 10 : 4), dp(4), dp(4), dp(4));
        view.setGravity(left ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER);
        view.setText(value);
        view.setTextSize(14);
        view.setTextColor(left ? ACCENT : INK);
        view.setBackground(touch(PANEL, 12, BORDER));
        view.setStateListAnimator(null);
        return view;
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        if (stroke != 0) shape.setStroke(1, stroke);
        return shape;
    }

    private RippleDrawable touch(int color, int radius, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff), shape(color, radius, stroke),
                shape(Color.WHITE, radius, 0));
    }

    private int dp(int value) { return Math.round(context.getResources().getDisplayMetrics().density * value); }

    static final class CategorySuggestions extends ArrayAdapter<String> {
        CategorySuggestions(Context context) { super(context, android.R.layout.simple_dropdown_item_1line); }

        private final Filter categoryFilter = new Filter() {
            @Override protected FilterResults performFiltering(CharSequence constraint) {
                List<String> suggestions = CategoryDictionary.suggestions(constraint == null ? "" : constraint.toString());
                FilterResults result = new FilterResults();
                result.values = suggestions;
                result.count = suggestions.size();
                return result;
            }

            @Override @SuppressWarnings("unchecked")
            protected void publishResults(CharSequence constraint, FilterResults result) {
                setNotifyOnChange(false);
                clear();
                if (result.values != null) addAll((List<String>) result.values);
                if (result.count == 0) notifyDataSetInvalidated();
                else notifyDataSetChanged();
            }
        };

        @Override public Filter getFilter() { return categoryFilter; }
    }
}
