package ru.cashback.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.*;
import android.text.method.DigitsKeyListener;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

/** Все изменения остаются в черновике до общего подтверждения. */
final class DraftRow extends LinearLayout {
    private static final int INK=0xfff0f5fc, MUTE=0xffafc3d6, MINT=0xff8de8ca;
    private final Offer draft;
    private final AutoCompleteTextView title, bank;
    private final EditText rate;
    private final TextView summary;
    private final LinearLayout details;
    private final TextView expand;
    private final List<Offer> peers;
    private final TextView fill;
    private final Runnable redraw;

    DraftRow(Context c,Offer o,List<String> names,List<Offer> siblings,Runnable refresh,Runnable remove) {
        super(c);
        draft=o;
        peers=siblings;
        redraw=refresh;
        setOrientation(VERTICAL);
        setPadding(0,dp(6),0,dp(9));
        LinearLayout first=line();
        title=new AutoCompleteTextView(c);
        input(title,"Категория",o.category,s->o.category=s);
        title.setTextSize(17);
        title.setThreshold(2);
        title.setAdapter(new OfferEditor.CategorySuggestions(c));
        title.setDropDownHeight(dp(144));
        first.addView(title,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
        rate=new EditText(c);
        TextView warning=label("Проверьте процент · "+o.rateWarning,0xffffca80,14);
        if (!o.rateWarning.isEmpty()) {
            warning.setVisibility(o.rate.isEmpty()?VISIBLE:GONE);
            warning.setPadding(dp(4),dp(2),dp(4),dp(4));
            warning.setOnClickListener(v->rate.requestFocus());
            addView(warning);
        }
        input(rate,"Ставка",o.rate.replace('.',','),s->{
            o.rate=s;
            if (!o.rateWarning.isEmpty()) warning.setVisibility(s.isEmpty()?VISIBLE:GONE);
        });
        rate.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        rate.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        rate.setRawInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        rate.setTextColor(MINT);
        rate.setTextSize(18);
        rate.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        first.addView(rate,new LayoutParams(dp(76),LayoutParams.WRAP_CONTENT));
        first.addView(label("%",MINT,17));
        if (remove!=null) {
            ImageButton trash=new ImageButton(c);
            trash.setImageResource(R.drawable.offer_trash);
            trash.setImageTintList(ColorStateList.valueOf(MUTE));
            trash.setBackgroundResource(android.R.drawable.list_selector_background);
            trash.setContentDescription("Убрать из черновика");
            trash.setOnClickListener(v->remove.run());
            first.addView(trash,new LayoutParams(dp(48),dp(48)));
        }
        if (!o.ocrOriginal.isEmpty()) {
            TextView undo=action("Вернуть «"+o.ocrOriginal+"»",v->{
                String original=o.ocrOriginal;
                o.ocrOriginal="";
                title.setText(original,false);
                title.setSelection(title.length());
                v.setVisibility(GONE);
            });
            addView(undo);
        }
        LinearLayout second=line();
        bank=new AutoCompleteTextView(c) {
            @Override public boolean enoughToFilter() { return true; }
        };
        input(bank,"Укажите банк",o.bank,s->{
            if (!Book.key(o.bank).equals(Book.key(s))) o.program="";
            o.bank=s;
            updateFill();
        });
        ArrayAdapter<String> options=BankNames.adapterForNames(c,names);
        bank.setAdapter(options);
        bank.setDropDownHeight(dp(152));
        bank.setOnClickListener(v->{
            if (bank.length()!=0 || bank.isPopupShowing()) return;
            options.getFilter().filter("",count->{
                if (count>0 && bank.length()==0 && bank.hasFocus() && bank.hasWindowFocus()) bank.showDropDown();
            });
        });
        bank.setTextColor(MUTE);
        second.addView(bank,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
        expand=action("Детали ▾",v->toggle());
        second.addView(expand);
        summary=label("",MUTE,13);
        summary.setPadding(dp(4),0,0,dp(4));
        addView(summary);
        summary.setOnClickListener(v->toggle());
        fill=action("Заполнить пустые банки на снимке",v->{
            String name=o.bank.trim();
            if (name.isEmpty()) return;
            for (Offer other:peers) if (other.bank.trim().isEmpty()) {
                other.bank=name;
                other.program="";
            }
            redraw.run();
        });
        addView(fill);
        updateFill();
        details=new LinearLayout(c);
        details.setOrientation(VERTICAL);
        details.setVisibility(GONE);
        addView(details);
        updateSummary();
    }

    private void updateFill() {
        fill.setVisibility(!draft.bank.trim().isEmpty() && bank.hasFocus()
                && peers.stream().anyMatch(a->a!=draft && a.bank.trim().isEmpty()) ? VISIBLE:GONE);
    }

    private void updateSummary() {
        List<String> bits=new ArrayList<>();
        if (!"Категория".equals(draft.kind)) bits.add(draft.kind);
        if (!draft.card.isEmpty()) bits.add(draft.card);
        try {
            Offer normalized=draft.copy();
            normalized.start=Book.iso(draft.start.trim());
            normalized.end=Book.iso(draft.end.trim());
            String period=Book.compactPeriod(normalized,java.time.LocalDate.now());
            if (!period.isEmpty()) bits.add(period);
        } catch(IllegalArgumentException ex) { bits.add("Проверьте даты"); }
        if (!draft.condition.isEmpty()) bits.add(draft.condition);
        summary.setText(String.join(" · ",bits));
        summary.setVisibility(bits.isEmpty() || details.getVisibility()==VISIBLE?GONE:VISIBLE);
    }

    private void toggle() {
        boolean open=details.getVisibility()!=VISIBLE;
        if (open && details.getChildCount()==0) {
            detail("Карта",draft.card,s->draft.card=s);
            detail("Условия",draft.condition,s->draft.condition=s);
            detail("С какого дня",dateText(draft.start),s->draft.start=s);
            detail("По какое число",dateText(draft.end),s->draft.end=s);
            List<String> types=new ArrayList<>(Arrays.asList("Категория","Партнёр","Сервис"));
            if (!types.contains(draft.kind)) types.add(draft.kind);
            Spinner type=new Spinner(getContext());
            type.setContentDescription("Тип предложения");
            type.setAdapter(new ArrayAdapter<>(getContext(),android.R.layout.simple_spinner_dropdown_item,types));
            type.setSelection(types.indexOf(draft.kind));
            type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> v,View child,int pos,long id) {draft.kind=types.get(pos);}
                public void onNothingSelected(AdapterView<?> v) {}
            });
            details.addView(type,new LayoutParams(LayoutParams.MATCH_PARENT,dp(48)));
        }
        details.setVisibility(open?VISIBLE:GONE);
        expand.setText(open?"Свернуть ▴":"Детали ▾");
        updateSummary();
    }

    private static String dateText(String value) {
        return value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") ? Book.show(value):value;
    }

    void focusTitle() {
        title.requestFocus();
        getContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                .showSoftInput(title,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }

    void invalid(String reason) {
        EditText field=draft.category.trim().isEmpty()?title:draft.bank.trim().isEmpty()?bank:reason.contains("процент") || reason.contains("Процент")?rate:null;
        if (field==null && details.getVisibility()!=VISIBLE) toggle();
        View target=field==null?details:field;
        if (field!=null) {field.requestFocus();field.setError(reason);}
        target.post(()->target.requestRectangleOnScreen(new android.graphics.Rect(0,0,target.getWidth(),target.getHeight())));
    }

    private void detail(String name,String value,Consumer<String> change) {
        TextView caption=label(name,MUTE,12);
        caption.setPadding(dp(4),dp(7),0,0);
        details.addView(caption);
        EditText field=new EditText(getContext());
        input(field,name,value,change);
        if(name.startsWith("С ") || name.startsWith("По ")) field.setHint("ДД.ММ.ГГГГ");
        details.addView(field,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    }

    private void input(EditText e,String hint,String value,Consumer<String> change) {
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO);
        e.setSaveEnabled(false);
        e.setText(value);
        e.setHint(hint);
        e.setContentDescription(hint);
        e.setTextColor(INK);
        e.setHintTextColor(MUTE);
        e.setTextSize(15);
        e.setBackgroundColor(0x00000000);
        e.setPadding(dp(4),0,dp(4),0);
        e.setMinHeight(dp(48));
        e.setOnFocusChangeListener((v,focused)->{
            v.setBackgroundColor(focused?0x1428e6bd:0);
            if (v==bank) updateFill();
        });
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t,int a,int b,int n) {}
            public void onTextChanged(CharSequence t,int a,int b,int n) {}
            public void afterTextChanged(Editable t) {change.accept(t.toString());}
        });
    }

    private int dp(int d) {return Math.round(d*getResources().getDisplayMetrics().density);}
    private LinearLayout line() {
        LinearLayout row=new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
        return row;
    }
    private TextView label(String name,int color,int size) {
        TextView t=new TextView(getContext());
        t.setText(name);
        t.setTextColor(color);
        t.setTextSize(size);
        return t;
    }
    private TextView action(String name,OnClickListener listener) {
        TextView t=label(name,MINT,14);
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8),0,dp(8),0);
        t.setBackgroundResource(android.R.drawable.list_selector_background);
        t.setOnClickListener(listener);
        t.setFocusable(true);
        return t;
    }
}
