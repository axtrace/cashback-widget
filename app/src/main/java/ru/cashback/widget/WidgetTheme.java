package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.widget.RemoteViews;

final class WidgetTheme {
    private static final String PREFERENCE="widgetTheme";
    private static final int DARK=0, LIGHT=1, SYSTEM=2;

    private static int selected(Context context) {
        int value=Store.prefs(context).getInt(PREFERENCE,DARK);
        return value>=DARK && value<=SYSTEM?value:DARK;
    }

    static boolean automatic(Context c) { return selected(c)==SYSTEM; }

    static boolean light(Context context) {
        int selection=selected(context);
        int night=context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return selection==LIGHT || selection==SYSTEM && night==Configuration.UI_MODE_NIGHT_NO;
    }

    static void panel(Context context,RemoteViews views) {
        if (automatic(context)) return;
        boolean light=light(context);
        int control=light?0xff344a65:0xffc3d5ef;
        views.setInt(R.id.panel,"setBackgroundResource",light?R.drawable.panel_light:R.drawable.panel);
        views.setInt(R.id.divider,"setBackgroundColor",light?0xffbacbd2:0xff344963);
        views.setInt(R.id.search,"setColorFilter",control);
        views.setTextColor(R.id.menu,control);
        views.setTextColor(R.id.query,control);
        views.setTextColor(R.id.choose,accent(light));
        views.setTextColor(R.id.empty,light?0xff344a65:0xffdae5f6);
    }

    static void tab(Context context,RemoteViews views) {
        if (automatic(context)) return;
        boolean light=light(context);
        views.setTextColor(R.id.all,light?0xff18283b:0xfff8fbff);
        views.setInt(R.id.indicator,"setBackgroundColor",accent(light));
    }

    static void row(RemoteViews views,boolean light) {
        views.setTextColor(R.id.heading,light?0xff77500f:0xffffca64);
        views.setTextColor(R.id.title,light?0xff18283b:0xfff5f9ff);
        views.setTextColor(R.id.rate,light?0xff18283b:0xfff9fbff);
        views.setTextColor(R.id.detail,light?0xff445970:0xffbcd0e6);
    }

    private static int accent(boolean light) {
        return light?0xff17654e:0xff72e2ae;
    }

    static void settings(Activity activity) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.widget_theme)
                .setSingleChoiceItems(R.array.widget_themes,selected(activity),(dialog,choice)->{
                    Store.prefs(activity).edit().putInt(PREFERENCE,choice).apply();
                    dialog.dismiss();
                    CashWidget.refresh(activity);
                })
                .setNegativeButton(android.R.string.cancel,null)
                .show();
    }
}
