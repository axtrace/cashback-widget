package ru.cashback.widget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/** В RemoteViews нет поля ввода. Окно хранит черновик до нажатия «Найти». */
public final class WidgetSearch extends Activity {
    static Intent intent(Context c,int id) {
        return new Intent(c,WidgetSearch.class).putExtra("id",id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
    }

    private int id;
    private EditText input;

    private void apply(String value) {
        if (CashWidget.ids(this).contains(id)) {
            Store.prefs(this).edit().putString("query"+id,value.trim()).apply();
            CashWidget.update(this,id);
        }
        finish();
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id=getIntent().getIntExtra("id",-1);
        if (!CashWidget.ids(this).contains(id)) { finish();return; }
        setFinishOnTouchOutside(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        int pad=Math.round(16*getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad,pad,pad,pad/2);
        input=new EditText(this);
        input.setHint(R.string.widget_search);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setText(state==null?Store.prefs(this).getString("query"+id,""):state.getString("draft",""));
        input.selectAll();
        input.setOnEditorActionListener((v,action,event)->{
            if (action!=EditorInfo.IME_ACTION_SEARCH && action!=EditorInfo.IME_NULL) return false;
            apply(input.getText().toString());
            return true;
        });
        box.addView(input,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout buttons=new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        box.addView(buttons,new LinearLayout.LayoutParams(-1,-2));
        action(buttons,"Очистить",()->apply(""));
        action(buttons,"Отмена",this::finish);
        action(buttons,"Найти",()->apply(input.getText().toString()));
        setContentView(box);
        input.requestFocus();
    }

    private void action(LinearLayout row,String label,Runnable task) {
        Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextColor(0xff83e4c0);
        b.setOnClickListener(v->task.run());
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (input!=null) state.putString("draft",input.getText().toString());
    }
}
