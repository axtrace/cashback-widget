package ru.cashback.widget;
import android.view.View;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import java.time.*;

public class CashWidget extends AppWidgetProvider {
    private static final String MODE = "ru.cashback.widget.MODE";
    private static final String DAY = "ru.cashback.widget.DAY";

    // ID выдаёт системный хост. Общие события и таймер принимает прежний CashWidget.
    static java.util.List<Integer> ids(Context c) {
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        java.util.List<Integer> ids=new java.util.ArrayList<>();
        for (WidgetVariant variant:WidgetVariant.values())
            for (int id:manager.getAppWidgetIds(variant.component(c))) ids.add(id);
        return ids;
    }

    static void refresh(Context c) {
        for (int id : ids(c)) update(c,id);
        schedule(c);
    }

    private static void schedule(Context c) {
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(c,0,new Intent(c,CashWidget.class).setAction(DAY),
                PendingIntent.FLAG_IMMUTABLE);
        if (ids(c).isEmpty()) { alarms.cancel(tick); return; }
        long next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        alarms.set(AlarmManager.RTC, next, tick);
    }

    @Override public void onReceive(Context c, Intent i) {
        String action = i.getAction();
        if (MODE.equals(action)) {
            int id=i.getIntExtra("id",-1);
            for (int current:ids(c)) if (id==current) {
                String bank=i.getStringExtra("filter");
                if (bank!=null) Store.prefs(c).edit().putString("filter"+id,bank).apply();
                else Store.prefs(c).edit().putBoolean("banks"+id,i.getBooleanExtra("banks",false)).apply();
                update(c,id);
            }
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(action) || DAY.equals(action) || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) refresh(c);
        else super.onReceive(c,i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] widgets) {
        for (int id : widgets) update(c,id);
        schedule(c);
    }
    @Override public void onDeleted(Context c,int[] widgets) {
        for (int id : widgets) Store.prefs(c).edit().remove("banks"+id).remove("filter"+id).remove("size"+id).remove("order"+id).apply();
    }
    @Override public void onDisabled(Context c) { schedule(c); }

    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,android.os.Bundle options) {
        update(c,id);
    }

    static java.util.List<String> banks(Context c) {
        java.util.List<String> result=new java.util.ArrayList<>();
        try {
            for (Book.Group g:Book.groups(Store.load(c),true,LocalDate.now())) result.add(g.name);
        } catch (IllegalStateException ignored) { /* Открытие приложения покажет ошибку хранилища. */ }
        return result;
    }

    static int capacity(int width) {
        // Отводим место под поля, меню и вкладку «Все». Остальные банки есть в ⋯.
        int padding=width<210 ? 14 : 28;
        return Math.max(0,(width-padding-38)/39-1);
    }

    private static void tab(Context c,RemoteViews parent,int id,String name,boolean active) {
        RemoteViews item=new RemoteViews(c.getPackageName(),R.layout.tab);
        boolean all=name.isEmpty();
        item.setViewVisibility(R.id.all,all?View.VISIBLE:View.GONE);
        item.setViewVisibility(R.id.brand,all?View.GONE:View.VISIBLE);
        if (!all) item.setImageViewBitmap(R.id.brand,BankIcon.of(c,name));
        item.setContentDescription(R.id.filter,(all?"Все":name)+(active?", выбрано":""));
        item.setViewVisibility(R.id.indicator,active?View.VISIBLE:View.INVISIBLE);
        Intent switcher=new Intent(c,CashWidget.class).setAction(MODE)
                .setData(Uri.parse("cashback://bank/"+id+"/"+active+"/"+Uri.encode(name)))
                .putExtra("id",id).putExtra("filter",active?"":name);
        item.setOnClickPendingIntent(R.id.filter,PendingIntent.getBroadcast(c,0,switcher,PendingIntent.FLAG_IMMUTABLE));
        parent.addView(R.id.tabs,item);
    }

    static void update(Context c,int id) {
        SharedPreferences p=Store.prefs(c);
        boolean banks=p.getBoolean("banks"+id,false);
        int size=p.getInt("size"+id,1);
        String filter=p.getString("filter"+id,"");
        java.util.List<String> names=banks(c);
        if (!names.contains(filter) && !filter.isEmpty()) {
            filter="";
            p.edit().remove("filter"+id).apply();
        }
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        android.os.Bundle options=m.getAppWidgetOptions(id);
        boolean landscape=c.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int width=options.getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH:
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
        if (width<=0) width=WidgetVariant.defaultWidth(c,m,id);
        boolean narrow=width<210;
        boolean quickPick=width>=210;
        int capacity=capacity(width)-(quickPick?1:0);
        if (names.indexOf(filter)>=capacity) {
            names.remove(filter);
            names.add(0,filter);
        }
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
        float density=c.getResources().getDisplayMetrics().density;
        int side=Math.round((narrow?7:14)*density);
        v.setViewPadding(R.id.panel,side,Math.round(4*density),side,Math.round(6*density));
        v.removeAllViews(R.id.tabs);
        // Когда помещается одна вкладка, активный фильтр можно снять нажатием на значок.
        tab(c,v,id,capacity==0?filter:"",capacity==0 || filter.isEmpty());
        for (int i=0;i<Math.min(capacity,names.size());i++) {
            String name=names.get(i);
            tab(c,v,id,name,name.equals(filter));
        }
        Intent settings=new Intent(c,WidgetMenu.class).putExtra("id",id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.menu,PendingIntent.getActivity(c,id,settings,
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        PendingIntent choose=PendingIntent.getActivity(c,id,
                new Intent(c,MainActivity.class).setAction("PICK_CASHBACK")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        v.setViewVisibility(R.id.choose,quickPick?View.VISIBLE:View.GONE);
        v.setOnClickPendingIntent(R.id.choose,choose);
        v.setOnClickPendingIntent(R.id.empty,choose);
        String order=p.getString("order"+id,Book.Order.GENERAL.name());
        Intent data=new Intent(c,OfferService.class).putExtra("banks",banks).putExtra("filter",filter)
                .putExtra("order",order).putExtra("size",size).putExtra("narrow",narrow)
                .setData(Uri.parse("cashback://v4/"+order+"/"+id+"/"+banks+"/"+size+"/"+narrow+"/"+Uri.encode(filter)));
        v.setRemoteAdapter(R.id.list,data);
        v.setEmptyView(R.id.list,R.id.empty);
        Intent browse=new Intent(c,MainActivity.class).setAction("DETAIL").putExtra("banks",banks)
                .setData(Uri.parse("cashback://detail/"+id+"/"+banks));
        int mutable=Build.VERSION.SDK_INT>=31 ? PendingIntent.FLAG_MUTABLE : 0;
        v.setPendingIntentTemplate(R.id.list,PendingIntent.getActivity(c,id,browse,mutable|PendingIntent.FLAG_UPDATE_CURRENT));
        m.updateAppWidget(id,v);
        m.notifyAppWidgetViewDataChanged(id,R.id.list);
    }
}
