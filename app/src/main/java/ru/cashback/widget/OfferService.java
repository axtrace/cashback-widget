package ru.cashback.widget;

import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.time.LocalDate;

public final class OfferService extends RemoteViewsService {
    private static final int[] NARROW_SP={12,13,16}, WIDE_SP={12,14,18};
    private static final int[] NARROW_PAD={1,3,5}, WIDE_PAD={2,5,7};

    static RemoteViews row(Context context,Book.Row line,int size,boolean narrow,boolean light) {
        int scale=Math.min(2,Math.max(0,size));
        int sp=(narrow?NARROW_SP:WIDE_SP)[scale];
        float density=context.getResources().getDisplayMetrics().density;
        int pad=Math.round((narrow?NARROW_PAD:WIDE_PAD)[scale]*density);
        boolean automatic=WidgetTheme.automatic(context);
        RemoteViews v=new RemoteViews(context.getPackageName(),automatic?R.layout.line_auto:R.layout.line);
        if (!automatic) WidgetTheme.row(v,light);
        v.setViewPadding(R.id.row,0,pad,0,pad);
        v.setViewVisibility(R.id.heading,line.heading.isEmpty()?View.GONE:View.VISIBLE);
        v.setTextViewText(R.id.heading,line.heading);
        v.setTextViewText(R.id.title,line.title);
        v.setViewPadding(R.id.title,0,0,Math.round((narrow?4:10)*density),0);
        v.setInt(R.id.title,"setMaxLines",narrow?2:1);
        v.setTextViewText(R.id.detail,line.detail);
        v.setViewVisibility(R.id.detail,line.detail.isEmpty()?View.GONE:View.VISIBLE);
        v.setTextViewText(R.id.rate,line.rate);
        v.setTextViewTextSize(R.id.title,TypedValue.COMPLEX_UNIT_SP,sp);
        v.setTextViewTextSize(R.id.rate,TypedValue.COMPLEX_UNIT_SP,sp);
        v.setTextViewTextSize(R.id.detail,TypedValue.COMPLEX_UNIT_SP,Math.max(11,sp-3));
        v.setImageViewBitmap(R.id.bank,android.graphics.Bitmap.createScaledBitmap(
                BankIcon.of(context,line.bank),64,64,true));
        v.setContentDescription(R.id.bank,line.bank+(line.card.isEmpty()?"":", "+line.card));
        v.setOnClickFillInIntent(R.id.row,new Intent().putExtra("group",line.group));
        return v;
    }

    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        int id=intent.getIntExtra("id",-1);
        boolean narrow=intent.getBooleanExtra("narrow",false);
        return new RemoteViewsFactory() {
            private List<Book.Row> rows=Collections.emptyList();
            private int size;
            private boolean light;
            public void onCreate() { onDataSetChanged(); }
            public void onDestroy() { rows=Collections.emptyList(); }
            public void onDataSetChanged() {
                android.content.SharedPreferences prefs=Store.prefs(OfferService.this);
                size=prefs.getInt("size"+id,1);
                light=WidgetTheme.light(OfferService.this);
                try { rows=Book.rows(Store.load(OfferService.this),prefs.getBoolean("banks"+id,false),
                        LocalDate.now(),prefs.getString("filter"+id,""),Book.Order.read(prefs.getString("order"+id,"")),
                        prefs.getString("query"+id,"")); }
                catch (IllegalStateException ex) { rows=Collections.emptyList(); }
            }
            public int getCount() {return rows.size();}
            public RemoteViews getViewAt(int pos) {
                if (pos<0 || pos>=rows.size()) return null;
                return row(OfferService.this,rows.get(pos),size,narrow,light);
            }
            public RemoteViews getLoadingView() {return null;}
            public int getViewTypeCount() {return 1;}
            public long getItemId(int pos) {return pos;}
            public boolean hasStableIds() {return false;}
        };
    }
}
