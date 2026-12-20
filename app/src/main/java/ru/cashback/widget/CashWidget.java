package ru.cashback.widget;
import android.view.View;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import java.time.*;
import java.util.*;

public class CashWidget extends AppWidgetProvider {
    private static final String MODE = "ru.cashback.widget.MODE";
    private static final String DAY = "ru.cashback.widget.DAY";

    // ID выдаёт системный хост. Общие события и таймер принимает прежний CashWidget.
    static List<Integer> ids(Context c) {
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        List<Integer> ids=new ArrayList<>();
        for (WidgetVariant variant:WidgetVariant.values())
            for (int id:manager.getAppWidgetIds(variant.component(c))) ids.add(id);
        return ids;
    }

    static void refresh(Context c) {
        for (int id : ids(c)) update(c,id);
        schedule(c);
    }

    // Отдельно от сохранения данных. Если лаунчер ещё не принял рассылку о замене
    // пакета, повторяем при первом открытии этой сборки и после загрузки хоста.
    static void restoreOnLaunch(Context c) {
        SharedPreferences p=Store.prefs(c);
        if (p.getInt("widgetBuild",0)!=BuildConfig.VERSION_CODE) {
            refresh(c);
            if (!ids(c).isEmpty()) p.edit().putInt("widgetBuild",BuildConfig.VERSION_CODE).apply();
        }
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
        if (WidgetKeys.ACTION.equals(action)) {
            int id=i.getIntExtra("id",-1);
            if (ids(c).contains(id)) WidgetKeys.press(c,id,i.getStringExtra("key"));
        } else if (MODE.equals(action)) {
            int id=i.getIntExtra("id",-1);
            for (int current:ids(c)) if (id==current) {
                String bank=i.getStringExtra("filter");
                if (i.getBooleanExtra("clearQuery",false)) Store.prefs(c).edit().remove("query"+id).apply();
                else if (bank!=null) Store.prefs(c).edit().putString("filter"+id,bank).apply();
                else Store.prefs(c).edit().putBoolean("banks"+id,i.getBooleanExtra("banks",false)).apply();
                update(c,id);
            }
        } else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            refresh(c);
            // После установки RemoteViewsService и хост могут подключаться в разном порядке.
            PendingResult pending=goAsync();
            Context app=c.getApplicationContext();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                try { refresh(app); } finally { if (pending!=null) pending.finish(); }
            },2500);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(action) || DAY.equals(action) || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) refresh(c);
        else super.onReceive(c,i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] widgets) {
        for (int id : widgets) update(c,id);
        schedule(c);
    }
    @Override public void onDeleted(Context c,int[] widgets) {
        for (int id : widgets) Store.prefs(c).edit().remove("banks"+id).remove("filter"+id).remove("size"+id).remove("order"+id).remove("query"+id).remove("typing"+id).remove("letters"+id).remove("alphabet"+id).apply();
    }
    @Override public void onDisabled(Context c) { schedule(c); }

    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,android.os.Bundle options) {
        update(c,id);
    }

    static List<String> banks(Context c) {
        List<String> result=new ArrayList<>();
        try {
            for (Book.Group g:Book.groups(Store.load(c),true,LocalDate.now())) result.add(g.name);
        } catch (IllegalStateException ignored) { /* Открытие приложения покажет ошибку хранилища. */ }
        return result;
    }

    static int capacity(int width) {
        int padding=width<210 ? 14 : 28;
        int controls=76+(width>=210 ? 38 : 0);
        // Одна ячейка отведена под «Все» или список банков. Остальные — под значки.
        return Math.max(0,(width-padding-controls)/27-1);
    }

    private static void tab(Context c,RemoteViews parent,int id,String name,boolean active,boolean picker,boolean tiny) {
        RemoteViews item=new RemoteViews(c.getPackageName(),WidgetTheme.automatic(c)?R.layout.tab_auto:R.layout.tab);
        WidgetTheme.tab(c,item);
        boolean all=name.isEmpty();
        item.setViewVisibility(R.id.all,all?View.VISIBLE:View.GONE);
        item.setViewVisibility(R.id.brand,all?View.GONE:View.VISIBLE);
        if (!all) item.setImageViewBitmap(R.id.brand,BankIcon.of(c,name));
        if (picker) {
            item.setTextViewText(R.id.all,tiny?"▾":"Все▾");
            item.setTextViewTextSize(R.id.all,android.util.TypedValue.COMPLEX_UNIT_SP,11);
        }
        item.setContentDescription(R.id.filter,(picker?"Выбрать банк":all?"Все":name)+(active?(all?", выбрано":", выбрано. Нажмите, чтобы показать все банки"):""));
        item.setViewVisibility(R.id.indicator,active?View.VISIBLE:View.INVISIBLE);
        Intent switcher=new Intent(c,CashWidget.class).setAction(MODE)
                .setData(Uri.parse("cashback://bank/"+id+"/"+active+"/"+Uri.encode(name)))
                .putExtra("id",id).putExtra("filter",active?"":name);
        PendingIntent tap=picker ? PendingIntent.getActivity(c,id,
                new Intent(c,WidgetMenu.class).setAction(WidgetMenu.BANK_PICKER).putExtra("id",id),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)
                : PendingIntent.getBroadcast(c,0,switcher,PendingIntent.FLAG_IMMUTABLE);
        item.setOnClickPendingIntent(R.id.filter,tap);
        parent.addView(R.id.tabs,item);
    }

    static boolean canEmbed(List<Book.Row> rows) {
        if (rows.size()>32) return false;
        int chars=0;
        for (Book.Row row:rows) {
            chars+=row.title.length()+row.group.length()+row.detail.length()+row.bank.length()+row.card.length();
            if (chars>16000) return false;
        }
        return true;
    }

    static int widgetWidth(Context c,int id) {
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        boolean landscape=c.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int width=manager.getAppWidgetOptions(id).getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH:
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
        return width>0?width:WidgetVariant.defaultWidth(c,manager,id);
    }

    static void update(Context c,int id) {
        SharedPreferences p=Store.prefs(c);
        boolean banks=p.getBoolean("banks"+id,false);
        int size=p.getInt("size"+id,1);
        String filter=p.getString("filter"+id,"");
        String query=p.getString("query"+id,"");
        boolean light=WidgetTheme.light(c);
        List<Offer> saved;
        boolean failed=false;
        try { saved=Store.load(c); }
        catch (IllegalStateException ex) { saved=Collections.emptyList();failed=true; }
        LocalDate today=LocalDate.now();
        List<String> names=new ArrayList<>();
        for (Book.Group group:Book.groups(saved,true,today)) names.add(group.name);
        if (!failed && !names.contains(filter) && !filter.isEmpty()) {
            boolean exists=false;
            for (Offer offer:saved) if (Book.key(offer.bank).equals(Book.key(filter))) {
                filter=offer.bank;
                exists=true;
                break;
            }
            if (exists && !names.contains(filter)) names.add(0,filter);
            if (!exists) { filter=""; p.edit().remove("filter"+id).apply(); }
        }
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        int width=widgetWidth(c,id);
        boolean narrow=width<210;
        boolean quickPick=width>=210;
        boolean search=true;
        int capacity=capacity(width);
        // Когда все банки занимают ровно всю панель, выбранный значок снимает фильтр.
        boolean onlyBanks=names.size()>1 && names.size()==capacity+1;
        if (onlyBanks) capacity++;
        if (names.indexOf(filter)>=capacity) {
            names.remove(filter);
            names.add(0,filter);
        }
        Book.Order order=Book.Order.read(p.getString("order"+id,""));
        List<Book.Row> rows=Book.rows(saved,banks,today,filter,order,query);
        // Для небольших коллекций передаём сами строки. Большой список или Android 8–11
        // оставляем прокручиваемым через сервис, чтобы не превышать лимит транзакции.
        boolean inline=Build.VERSION.SDK_INT>=31 && canEmbed(rows);
        // При повторном использовании ListView Android может оставить прежний адаптер
        // после очистки запроса. Для каждой реализации даём хосту отдельный layoutId.
        boolean auto=WidgetTheme.automatic(c);
        int layout=inline ? (auto?R.layout.widget_auto:R.layout.widget)
                : (auto?R.layout.widget_service_auto:R.layout.widget_service);
        RemoteViews v=new RemoteViews(c.getPackageName(),layout);
        WidgetTheme.panel(c,v);
        float density=c.getResources().getDisplayMetrics().density;
        int side=Math.round((narrow?7:14)*density);
        v.setViewPadding(R.id.panel,side,Math.round(4*density),side,Math.round(6*density));
        v.removeAllViews(R.id.tabs);
        // Если все банки не помещаются, первая вкладка открывает полный список.
        if (!onlyBanks) tab(c,v,id,"",filter.isEmpty(),names.size()>capacity,width<117);
        for (int i=0;i<Math.min(capacity,names.size());i++) {
            String name=names.get(i);
            tab(c,v,id,name,name.equals(filter),false,false);
        }
        v.setOnClickPendingIntent(R.id.menu,PendingIntent.getActivity(c,id,new Intent(c,WidgetMenu.class).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        PendingIntent choose=PendingIntent.getActivity(c,id,
                new Intent(c,MainActivity.class).setAction("PICK_CASHBACK")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        v.setViewVisibility(R.id.choose,quickPick?View.VISIBLE:View.GONE);
        v.setOnClickPendingIntent(R.id.choose,choose);
        PendingIntent find=WidgetKeys.button(c,id,"open");
        v.setViewVisibility(R.id.search,search?View.VISIBLE:View.GONE);
        v.setOnClickPendingIntent(R.id.search,find);
        boolean typing=WidgetKeys.render(c,v,id,width);
        v.setViewVisibility(R.id.query,query.isEmpty() || typing?View.GONE:View.VISIBLE);
        v.setTextViewText(R.id.query,c.getString(R.string.query_chip,query));
        v.setContentDescription(R.id.query,c.getString(R.string.clear_query)+", "+query);
        Intent clear=new Intent(c,CashWidget.class).setAction(MODE).putExtra("id",id).putExtra("clearQuery",true);
        v.setOnClickPendingIntent(R.id.query,PendingIntent.getBroadcast(c,id,clear,PendingIntent.FLAG_IMMUTABLE));
        int message=failed?R.string.read_error:!query.isEmpty()?R.string.no_match:
                saved.isEmpty()?R.string.empty:R.string.no_active;
        v.setTextViewText(R.id.empty,c.getString(message));
        PendingIntent open=PendingIntent.getActivity(c,id,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.empty,failed?open:!query.isEmpty()?
                find:saved.isEmpty()?choose:open);
        if (Build.VERSION.SDK_INT>=31 && inline) {
            RemoteViews.RemoteCollectionItems.Builder items=new RemoteViews.RemoteCollectionItems.Builder()
                    .setViewTypeCount(1).setHasStableIds(false);
            for (int i=0;i<rows.size();i++) items.addItem(i,OfferService.row(c,rows.get(i),size,narrow,light));
            v.setRemoteAdapter(R.id.list,items.build());
        } else {
            // Отдельное подключение для каждой сборки. Фильтры читаются из локального хранилища.
            Intent data=new Intent(c,OfferService.class).putExtra("id",id).putExtra("narrow",narrow)
                    .setData(Uri.parse("cashback://rows/"+BuildConfig.VERSION_CODE+"/"+id+"/"+narrow+"/"+light+"/"+WidgetTheme.automatic(c)));
            v.setRemoteAdapter(R.id.list,data);
        }
        v.setEmptyView(R.id.list,R.id.empty);
        Intent browse=new Intent(c,MainActivity.class).setAction("DETAIL").putExtra("banks",banks)
                .setData(Uri.parse("cashback://detail/"+id+"/"+banks));
        int mutable=Build.VERSION.SDK_INT>=31 ? PendingIntent.FLAG_MUTABLE : 0;
        v.setPendingIntentTemplate(R.id.list,PendingIntent.getActivity(c,id,browse,mutable|PendingIntent.FLAG_UPDATE_CURRENT));
        if (typing) v.setScrollPosition(R.id.list,0);
        m.updateAppWidget(id,v);
        if (!inline) m.notifyAppWidgetViewDataChanged(id,R.id.list);
    }
}
