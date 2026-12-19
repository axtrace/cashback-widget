package ru.cashback.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;

enum WidgetVariant {
    SMALL(SmallWidget.class, R.string.widget_2x2),
    WIDE(WideWidget.class, R.string.widget_4x2),
    STANDARD(CashWidget.class, R.string.widget_4x3),
    LARGE(LargeWidget.class, R.string.widget_4x4);

    final Class<? extends CashWidget> provider;
    final int label;

    WidgetVariant(Class<? extends CashWidget> provider, int label) {
        this.provider=provider;
        this.label=label;
    }

    ComponentName component(Context context) {
        return new ComponentName(context,provider);
    }

    static int defaultWidth(Context context, AppWidgetManager manager,int id) {
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
        return info!=null && SMALL.component(context).equals(info.provider) ? 110 : 250;
    }
}
