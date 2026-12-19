package ru.cashback.widget;
import android.view.View;

import android.content.Intent;
import android.util.TypedValue;
import android.widget.*;
import java.util.*;
import java.time.LocalDate;

public final class OfferService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        boolean banks=intent.getBooleanExtra("banks",false);
        int size=Math.min(2,Math.max(0,intent.getIntExtra("size",1)));
        Book.Order order=Book.Order.read(intent.getStringExtra("order"));
        String filter=intent.getStringExtra("filter");
        boolean narrow=intent.getBooleanExtra("narrow",false);
        int sp=(narrow?new int[]{12,13,16}:new int[]{12,14,18})[size];
        float density=getResources().getDisplayMetrics().density;
        int pad=Math.round((narrow?new int[]{1,3,5}:new int[]{2,5,7})[size]*density);
        return new RemoteViewsFactory() {
            private List<Book.Row> rows=Collections.emptyList();
            public void onCreate() { onDataSetChanged(); }
            public void onDestroy() { rows=Collections.emptyList(); }
            public void onDataSetChanged() {
                try { rows=Book.rows(Store.load(OfferService.this),banks,LocalDate.now(),filter==null?"":filter,order); }
                catch (IllegalStateException ex) { rows=Collections.emptyList(); }
            }
            public int getCount() {return rows.size();}
            public RemoteViews getViewAt(int pos) {
                if (pos<0 || pos>=rows.size()) return null;
                Book.Row line=rows.get(pos);
                RemoteViews v=new RemoteViews(getPackageName(),R.layout.line);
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
                v.setImageViewBitmap(R.id.bank,BankIcon.of(OfferService.this,line.bank));
                v.setContentDescription(R.id.bank,line.bank+(line.card.isEmpty()?"":", "+line.card));
                v.setOnClickFillInIntent(R.id.row,new Intent().putExtra("group",line.group));
                return v;
            }
            public RemoteViews getLoadingView() {return null;}
            public int getViewTypeCount() {return 1;}
            public long getItemId(int pos) {return pos;}
            public boolean hasStableIds() {return false;}
        };
    }
}
