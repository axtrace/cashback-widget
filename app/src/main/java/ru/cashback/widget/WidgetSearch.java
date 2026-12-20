package ru.cashback.widget;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** RemoteViews не поддерживает EditText. Совмещаем плавающее поле с шапкой виджета. */
public final class WidgetSearch extends Activity {
    private static final ExecutorService RENDER=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable filter=this::filter;
    private volatile int revision;
    private int id,widthDp;
    private boolean light;
    private EditText input;
    private LinearLayout result;
    private TextView title,rate,clear;
    private SearchPosition.Anchor anchor;
    private final Rect visible=new Rect();

    static Intent intent(Context c,int id,SearchPosition.Anchor anchor) {
        return new Intent(c,WidgetSearch.class)
                .setAction("ru.cashback.widget.SEARCH")
                .setData(Uri.parse("cashback://search/"+id+"/"+anchor))
                .putExtra("id",id).putExtra("anchor",anchor.name())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
    }

    static PendingIntent launcher(Context c,int id,SearchPosition.Anchor anchor) {
        // Координаты нажатия приходят в fillInIntent от RemoteViews. При IMMUTABLE
        // они теряются. Компонент, действие, URI, экземпляр и тип кнопки заданы заранее.
        Intent target=intent(c,id,anchor);
        if (anchor==SearchPosition.Anchor.MENU) {
            target.setClass(c,WidgetMenu.class).setAction("ru.cashback.widget.MENU")
                    .setData(Uri.parse("cashback://menu/"+id));
        }
        int mutable=Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0;
        return PendingIntent.getActivity(c,id,target,mutable|PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle state) {
        light=WidgetTheme.light(this);
        if (light) setTheme(R.style.WidgetSearchBarLight);
        super.onCreate(state);
        id=getIntent().getIntExtra("id",-1);
        if (!CashWidget.ids(this).contains(id)) { finish();return; }
        widthDp=CashWidget.widgetWidth(this,id);
        // Лаунчер может ещё держать старый PendingIntent предыдущей версии.
        anchor=SearchPosition.Anchor.SEARCH;
        String source=getIntent().getStringExtra("anchor");
        for (SearchPosition.Anchor kind:SearchPosition.Anchor.values())
            if (kind.name().equals(source)) anchor=kind;
        setFinishOnTouchOutside(true);
        Window window=getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setGravity(Gravity.TOP|Gravity.START);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panel=new GradientDrawable();
        panel.setColor(light?0xfff2f6f8:0xff172841);
        panel.setCornerRadius(dp(18));
        panel.setStroke(dp(1),light?0xff56917f:0xff4b8c83);
        box.setBackground(panel);
        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(bar,new LinearLayout.LayoutParams(-1,dp(48)));
        input=new EditText(this);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setPadding(dp(16),0,0,0);
        input.setTextColor(light?0xff18283b:0xfff5f9ff);
        input.setHintTextColor(light?0xff445970:0xffbcd0e6);
        input.setHint(R.string.search_hint);
        input.setTextSize(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                |EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_FULLSCREEN);
        input.setText(Store.prefs(this).getString("query"+id,""));
        input.selectAll();
        input.setOnEditorActionListener((v,action,event)->{
            if (action!=EditorInfo.IME_ACTION_DONE && action!=EditorInfo.IME_NULL) return false;
            finish();
            return true;
        });
        bar.addView(input,new LinearLayout.LayoutParams(0,-1,1));
        clear=button(bar,"×",R.string.clear_query,light?0xff344a65:0xffc3d5ef,()->input.setText(""));
        button(bar,"✓",R.string.close_search,light?0xff17654e:0xff72e2ae,this::finish);
        clear.setVisibility(input.length()==0?View.GONE:View.VISIBLE);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {
                revision++;
                clear.setVisibility(s.length()==0?View.GONE:View.VISIBLE);
                title.setText("");
                rate.setText("");
                ui.removeCallbacks(filter);
                ui.postDelayed(filter,s.length()==0?0:115);
            }
        });
        result=new LinearLayout(this);
        result.setGravity(Gravity.CENTER_VERTICAL);
        result.setPadding(dp(16),0,dp(16),dp(6));
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        title=new TextView(this);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTextColor(light?0xff18283b:0xfff5f9ff);
        result.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        rate=new TextView(this);
        rate.setPadding(dp(8),0,0,0);
        rate.setTextColor(light?0xff17654e:0xff72e2ae);
        result.addView(rate);
        box.addView(result,new LinearLayout.LayoutParams(-1,dp(34)));
        setContentView(box);
        box.getViewTreeObserver().addOnGlobalLayoutListener(this::place);
        // Высота плавающего окна не меняется вместе с клавиатурой, поэтому
        // одного OnGlobalLayoutListener недостаточно при открытии и смене IME.
        box.setOnApplyWindowInsetsListener((view,insets)->{
            view.post(this::place);
            return view.onApplyWindowInsets(insets);
        });
        place();
        input.requestFocus();
    }

    private TextView button(LinearLayout bar,String text,int description,int color,Runnable click) {
        TextView b=new TextView(this);
        b.setGravity(Gravity.CENTER);
        b.setText(text);
        b.setTextSize(22);
        b.setTextColor(color);
        b.setContentDescription(getString(description));
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setOnClickListener(v->click.run());
        b.setFocusable(true);
        bar.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));
        return b;
    }

    private void place() {
        if (isFinishing() || isDestroyed()) return;
        Window window=getWindow();
        View decor=window.getDecorView();
        if (decor.isAttachedToWindow()) decor.getWindowVisibleDisplayFrame(visible);
        if (visible.isEmpty()) {
            android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
            visible.set(0,0,metrics.widthPixels,metrics.heightPixels);
        }
        if (Build.VERSION.SDK_INT>=30 && decor.isAttachedToWindow()) {
            WindowMetrics metrics=getWindowManager().getCurrentWindowMetrics();
            int keyboard=metrics.getWindowInsets().getInsets(WindowInsets.Type.ime()).bottom;
            if (keyboard>0) visible.bottom=Math.min(visible.bottom,metrics.getBounds().bottom-keyboard);
        }
        Rect r=getIntent().getSourceBounds();
        SearchPosition p=SearchPosition.place(getResources().getDisplayMetrics().density,
                visible.width(),visible.height(),widthDp,anchor,
                r==null?0:r.left-visible.left,r==null?0:r.top-visible.top,
                r==null?0:r.width(),r==null?0:r.height());
        result.setVisibility(p.preview?View.VISIBLE:View.GONE);
        WindowManager.LayoutParams params=window.getAttributes();
        int height=dp(48)+(p.preview?dp(34):0);
        if (params.x==p.left && params.y==p.top && params.width==p.width && params.height==height) return;
        params.x=p.left;
        params.y=p.top;
        params.width=p.width;
        params.height=height;
        window.setAttributes(params);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && input!=null) {
            input.post(()->{
                if (input.hasWindowFocus()) {
                    getSystemService(InputMethodManager.class).showSoftInput(input,0);
                    input.postDelayed(this::place,350);
                }
            });
        }
    }

    private void saveQuery() {
        String key="query"+id;
        String query=input.getText().toString().trim();
        SharedPreferences prefs=Store.prefs(this);
        if (query.equals(prefs.getString(key,""))) return;
        if (query.isEmpty()) prefs.edit().remove(key).apply();
        else prefs.edit().putString(key,query).apply();
    }

    private void filter() {
        int current=++revision;
        Context app=getApplicationContext();
        saveQuery();
        RENDER.execute(()->{
            if (revision!=current) return;
            CashWidget.render(app,id,(publish,first,empty)->ui.post(()->{
                if (revision!=current || isFinishing()) return;
                publish.run();
                title.setText(first==null?getString(empty):getString(R.string.search_result,first.title,first.bank));
                rate.setText(first==null?"":first.rate);
            }));
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (input!=null) filter();
    }

    @Override protected void onPause() {
        revision++;
        ui.removeCallbacks(filter);
        if (input!=null && AppWidgetManager.getInstance(this).getAppWidgetInfo(id)!=null) {
            // Включая закрытие до истечения задержки и поворот экрана.
            saveQuery();
            CashWidget.update(this,id);
        }
        super.onPause();
    }
}
