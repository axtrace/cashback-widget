package ru.cashback.widget;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class WidgetMenu extends Activity {
    static final String BANK_PICKER="ru.cashback.widget.BANK_PICKER";
    private int id;
    private SharedPreferences prefs;
    private int dp(int d) {return Math.round(d*getResources().getDisplayMetrics().density);}

    private void label(LinearLayout parent,String name) {
        TextView text=new TextView(this);
        text.setText(name);
        text.setTextColor(0xffabc1dc);
        text.setTextSize(13);
        text.setPadding(dp(6),dp(12),0,dp(4));
        parent.addView(text);
    }
    private void choice(LinearLayout parent,String name,boolean selected,Runnable action) {
        TextView item=new TextView(this);
        item.setText(name);
        item.setTextSize(16);
        item.setTextColor(selected?0xffffd66b:0xfff8f6f7);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(6),0,dp(6),0);
        item.setMinHeight(dp(44));
        item.setBackgroundResource(android.R.drawable.list_selector_background);
        item.setOnClickListener(v->{action.run();CashWidget.update(this,id);finish();});
        if (selected) {
            item.setTypeface(Typeface.DEFAULT_BOLD);
            item.setText(getString(R.string.checked,name));
        }
        parent.addView(item,new LinearLayout.LayoutParams(-1,-2));
    }

    private void bankChoices(LinearLayout l) {
        label(l,"Фильтр по банку");
        String selected=prefs.getString("filter"+id,"");
        List<String> names=CashWidget.banks(this);
        names.add(0,"");
        for (String name:names) choice(l,name.isEmpty()?"Все":name,name.equals(selected),
                ()->prefs.edit().putString("filter"+id,name).apply());
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setFinishOnTouchOutside(true);
        id=getIntent().getIntExtra("id",-1);
        if (id<0) { finish();return; }
        prefs=Store.prefs(this);
        ScrollView scroll=new ScrollView(this);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16),dp(8),dp(16),dp(14));
        scroll.addView(l);
        if (BANK_PICKER.equals(getIntent().getAction())) {
            bankChoices(l);
            setContentView(scroll);
            return;
        }
        choice(l,getString(R.string.widget_search),false,()->
                prefs.edit().putBoolean("typing"+id,true).remove("letters"+id).apply());
        label(l,"Масштаб");
        String[] scales={"Компактный","Обычный","Крупный"};
        for (int i=0;i<scales.length;i++) {
            final int size=i;
            choice(l,scales[i],i==prefs.getInt("size"+id,1),
                    ()->prefs.edit().putInt("size"+id,size).apply());
        }
        label(l,"Сортировка");
        Book.Order current=Book.Order.read(prefs.getString("order"+id,""));
        for (Book.Order order:Book.Order.values())
            choice(l,order.title,order==current,()->prefs.edit().putString("order"+id,order.name()).apply());
        label(l,"Предложения");
        boolean banks=prefs.getBoolean("banks"+id,false);
        choice(l,"По категориям",!banks,()->prefs.edit().putBoolean("banks"+id,false).apply());
        choice(l,"По банкам",banks,()->prefs.edit().putBoolean("banks"+id,true).apply());
        choice(l,"Открыть «Кешу»",false,()->startActivity(Intent.makeMainActivity(
                new ComponentName(this,MainActivity.class)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        // Меню скрыто из «Недавних». Для импорта нужна собственная задача,
        // чтобы можно было вернуться к проверке после сворачивания.
        choice(l,"Выбрать скриншоты",false,()->startActivity(new Intent(this,MainActivity.class)
                .setAction("PICK_CASHBACK").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK)));
        choice(l,getString(R.string.feedback),false,()->startActivity(new Intent(this,FeedbackActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        bankChoices(l);
        setContentView(scroll);
    }
}
