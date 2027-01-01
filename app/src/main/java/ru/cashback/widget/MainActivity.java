package ru.cashback.widget;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class MainActivity extends Activity {
    private static final int INK=0xfff4f7fb, TEAL=0xff83e4c0, LIGHT=0xff20394a, MUTED=0xffb9c9d9,
            PANEL=0xff192b40, BACK=0xff101b2b, WARN=0xffc7dadf, RED=0xffffa7be, PICK=54;
    private static final int HOME=0, REVIEW=1, WAIT=2;
    private LinearLayout body, footer, results;
    private ScrollView scroll;
    private State state;

    // В памяти остаются только текст и редактируемые поля. При уничтожении процесса они исчезнут.
    private static final class State {
        MainActivity owner;
        int screen, done, count;
        boolean banks, expanded, selecting;
        final Set<Offer> selected=new LinkedHashSet<>();
        void clearSelection() { selecting=false; selected.clear(); }
        String query="";
        String group;
        ArrayList<Offer> saved;
        Offer editing;
        List<Reader.Page> pages = new ArrayList<>();
        int y;
        volatile boolean cancelled;
        void render() { if (owner != null) owner.draw(); }
    }

    @Override public Object onRetainNonConfigurationInstance() {
        state.y = scroll == null ? 0 : scroll.getScrollY();
        return state;
    }
    @Override protected void onDestroy() {
        if (state.owner == this) state.owner = null;
        if (isFinishing()) state.cancelled = true;
        super.onDestroy();
    }
    @Override protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        state = (State)getLastNonConfigurationInstance();
        if (state == null) {
            state = new State();
            if ("DETAIL".equals(getIntent().getAction())) {
                state.banks = getIntent().getBooleanExtra("banks",false);
                state.group = getIntent().getStringExtra("group");
            }
        }
        state.owner = this;
        try { if (state.saved == null) state.saved = Store.load(this); }
        catch (IllegalStateException ex) {
            new ProtectedDialog(this).setMessage(ex.getMessage()).setCancelable(false)
                    .setPositiveButton("Закрыть",(d,w)->finish()).show();
            return;
        }
        CashWidget.restoreOnLaunch(this);
        draw();
        if (bundle==null) {
            Intent launch=getIntent();
            if (ScreenshotPicker.isShare(launch)) {
                setIntent(new Intent(this,MainActivity.class));
                startImport(launch,true);
            } else if ("PICK_CASHBACK".equals(launch.getAction())) pick();
        }
        if (state.y > 0) scroll.post(()->scroll.scrollTo(0,state.y));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (state.saved==null || isFinishing()) return;
        if (ScreenshotPicker.isShare(intent)) startImport(intent,true);
        else if ("PICK_CASHBACK".equals(intent.getAction())) pick();
    }

    @Override protected void onResume() {
        super.onResume();
        UpdateJob.ensure(this);
        if (state.screen == HOME && state.saved != null) {
            try { int y=scroll==null ? 0 : scroll.getScrollY(); ArrayList<Offer> latest=Store.load(this);
                if (!sameContents(state.saved,latest)) {
                    state.clearSelection();
                    state.saved=latest;
                    if (latest.isEmpty()) state.query="";
                }
                draw(); scroll.post(()->scroll.scrollTo(0,y)); }
            catch (IllegalStateException ex) { toast(ex.getMessage()); finish(); }
        }
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }
    private void toast(String msg) { Toast.makeText(this,msg,Toast.LENGTH_LONG).show(); }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private LinearLayout row(LinearLayout parent) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        return l;
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout l = column();
        l.setBackground(shape(0xff162639,12));
        l.setPadding(dp(12),dp(8),dp(12),dp(8));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin = dp(7);
        parent.addView(l,p);
        return l;
    }
    private TextView text(LinearLayout parent,String value,int size,int color,boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setPadding(0,dp(3),0,dp(3));
        parent.addView(t);
        return t;
    }
    private void stretch(View v) { v.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1)); }
    private Button button(LinearLayout parent,String label,boolean primary,Runnable work) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setTextColor(primary?BACK:TEAL);
        GradientDrawable surface=shape(primary?TEAL:0x101f9b9b,11);
        if (!primary) surface.setStroke(1,0x59688da0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x2dffffff),surface,null));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(8),dp(8),dp(8),dp(8));
        b.setOnClickListener(v -> work.run());
        boolean horizontal = parent.getOrientation()==LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(horizontal?0:MATCH_PARENT,WRAP_CONTENT,horizontal?1:0);
        if (horizontal && parent.getChildCount()>0) p.leftMargin=dp(6);
        p.topMargin=dp(6);
        parent.addView(b,p);
        return b;
    }

    private void draw() {
        draftViews.clear();
        removeSelected=null;
        // Разрешаем снимок только стартовой страницы без данных.
        if (state.screen==HOME && state.group==null && state.query.isEmpty() && state.saved.isEmpty() && state.pages.isEmpty())
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        scroll = new ScrollView(this);
        scroll.setSaveEnabled(false);
        body = column();
        body.setPadding(dp(18),dp(16),dp(18),dp(18));
        scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        footer = column();
        footer.setPadding(dp(18),dp(6),dp(18),dp(14));
        root.addView(footer);
        setContentView(root);
        if (state.screen==HOME) home();
        else if (state.screen==WAIT) {
            text(body,"Читаю скриншоты",26,INK,true);
            text(body,"Обработано " + state.done + " из " + state.count,17,MUTED,false);
            body.addView(new ProgressBar(this));
            button(footer,"Отменить",false,this::discard);
        } else review();
    }

    private final BroadcastReceiver dateChanged=new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (state.screen==HOME && state.saved!=null) renderOffers();
        }
    };
    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter=new IntentFilter(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT>=33) registerReceiver(dateChanged,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(dateChanged,filter);
    }
    @Override protected void onStop() {
        unregisterReceiver(dateChanged);
        super.onStop();
    }

    private Button icon(LinearLayout parent,String glyph,String label,Runnable action) {
        Button b=button(parent,glyph,false,action);
        b.setContentDescription(label);
        b.setTooltipText(label);
        b.setPadding(0,0,0,0);
        b.setTextSize(22);
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),dp(48));
        lp.leftMargin=dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private void home() {
        if (state.selecting) {
            text(body,"Выберите предложения",21,INK,true);
            if (!state.query.isEmpty()) text(body,"Поиск · "+state.query,14,MUTED,false);
        } else if (state.group!=null) {
            text(body,state.group,26,INK,true);
            button(body,"← Все предложения",false,()->{state.group=null; draw();});
        } else {
            LinearLayout header=row(body);
            TextView title=text(header,"Кеша",27,INK,true);
            android.graphics.drawable.Drawable logo=getDrawable(R.drawable.icon);
            logo.setBounds(0,0,dp(40),dp(40));
            title.setCompoundDrawables(logo,null,null,null);
            title.setCompoundDrawablePadding(dp(9));
            title.setGravity(Gravity.CENTER_VERTICAL);
            stretch(title);
            icon(header,"↕","Сортировка · "+order().title,this::chooseOrder);
            icon(header,"⋯","Настройки",this::settings);
            LinearLayout tabs = row(body);
            button(tabs,"Категории",!state.banks,()->{state.banks=false;draw();});
            button(tabs,"Банки",state.banks,()->{state.banks=true;draw();});
            if (!state.saved.isEmpty()) {
                LinearLayout find=row(body);
                find.setPadding(0,dp(10),0,0);
                EditText search=new EditText(this);
                search.setHint("Поиск по категориям");
                search.setTextColor(INK);
                search.setHintTextColor(MUTED);
                search.setSingleLine(true);
                search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                        | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
                search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
                search.setBackground(shape(PANEL,14));
                search.setPadding(dp(14),0,dp(10),0);
                search.setTextSize(16);
                search.setText(state.query);
                search.setSelection(state.query.length());
                find.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
                Button clear=icon(find,"×","Очистить поиск",()->search.setText(""));
                clear.setVisibility(state.query.isEmpty()?View.GONE:View.VISIBLE);
                search.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
                    public void onTextChanged(CharSequence s,int start,int before,int count) {}
                    public void afterTextChanged(Editable s) {
                        state.query=s.toString();
                        clear.setVisibility(s.length()==0?View.GONE:View.VISIBLE);
                        renderOffers();
                    }
                });
            }
        }
        results=column();
        body.addView(results);
        renderOffers();
        if (state.group==null && state.saved.isEmpty()) {
            LinearLayout demo=card(body);
            text(demo,"Пример виджета",14,TEAL,true);
            String[][] sample={{"Все покупки","1%","Т-Банк"},{"Супермаркеты","10%","Яндекс Пэй"},{"Аптеки","7,5%","Сбер"}};
            for (String[] row:sample) {
                LinearLayout line=row(demo);
                stretch(text(line,row[0],16,INK,false));
                TextView rate=text(line,row[1],16,INK,true);
                badge(rate,row[2]);
            }
            text(body,"Снимки и данные предложений остаются на телефоне. Кеша подключается к сети только для обновлений.",14,MUTED,false);
            pinWidget();
        }
        if (state.selecting) {
            LinearLayout actions=row(footer);
            button(actions,"Отмена",false,this::stopSelecting);
            removeSelected=button(actions,"Удалить",true,()->remove(new ArrayList<>(state.selected),false,false));
            updateSelection();
            return;
        }
        Button choose=button(footer,"Выбрать скриншоты",true,this::pick);
        choose.setTooltipText("Удерживайте, чтобы выбрать через «Файлы»");
        choose.setOnLongClickListener(v->{ pickFiles(); return true; });
        button(footer,"Добавить вручную",false,()->edit(new Offer(),o->reviewOne(null,o)));
    }

    private void pinWidget() {
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        if (manager.isRequestPinAppWidgetSupported())
            button(body,"Добавить виджет",false,()->chooseWidget(manager));
        else text(body,"В меню виджетов главного экрана выберите «Кеша» и размер.",15,MUTED,false);
    }

    private void settings() {
        List<String> names=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        names.add(getString(R.string.widget_theme));
        actions.add(()->WidgetTheme.settings(this));
        names.add(UpdateActivity.label(this));
        actions.add(()->startActivity(new Intent(this,UpdateActivity.class)));
        names.add("Словарь категорий");
        actions.add(()->CategorySharing.show(this));
        names.add("Добавить виджет");
        actions.add(()->chooseWidget(AppWidgetManager.getInstance(this)));
        names.add(getString(R.string.feedback));
        actions.add(()->startActivity(new Intent(this,FeedbackActivity.class)));
        List<Offer> expired=OfferDates.expired(state.saved,LocalDate.now());
        if (!expired.isEmpty()) {
            names.add("Удалить истёкшие ("+expired.size()+")");
            actions.add(()->remove(expired,false,true));
        }
        if (!state.saved.isEmpty()) {
            List<Offer> all=new ArrayList<>(state.saved);
            names.add("Удалить все предложения ("+all.size()+")");
            actions.add(()->remove(all,true,false));
        }
        new ProtectedDialog(this).setTitle("Настройки")
                .setItems(names.toArray(new String[0]),(d,i)->actions.get(i).run())
                .setNegativeButton("Закрыть",null).show();
    }

    private void renderOffers() {
        results.removeAllViews();
        LocalDate today=LocalDate.now();
        List<Offer> matched=new ArrayList<>(), future=new ArrayList<>(), expired=new ArrayList<>();
        for (Offer o:state.saved) {
            if (!CategoryDictionary.matches(o.category,state.query)) continue;
            if (Book.active(o,today)) matched.add(o);
            else if (OfferDates.expired(o,today)) expired.add(o);
            else future.add(o);
        }
        if (!state.saved.isEmpty() && !state.selecting) {
            LinearLayout controls=row(results);
            stretch(text(controls,order().title,13,MUTED,false));
            Button select=button(controls,"Выбрать",false,()->startSelecting(null));
            select.setLayoutParams(new LinearLayout.LayoutParams(WRAP_CONTENT,dp(48)));
            select.setBackgroundResource(android.R.drawable.list_selector_background);
        }
        if (state.selecting) {
            state.selected.removeIf(o->state.group!=null ? !matched.contains(o)
                    : !state.expanded && expired.contains(o));
            updateSelection();
        }
        int count=0;
        for (Book.Group g:Book.groups(matched,state.banks,today,order())) {
            if (state.group!=null && !Book.key(state.group).equals(Book.key(g.name))) continue;
            count++;
            LinearLayout panel=card(results);
            if (state.group==null) {
                TextView heading=text(panel,g.name,18,INK,true);
                if (state.banks) badge(heading,g.name);
            }
            for (Offer o:g.offers) {
                LinearLayout item=column();
                panel.addView(item,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
                LinearLayout line=row(item);
                TextView label=text(line,state.banks?Book.name(o):
                        o.bank+(Book.visible(o.card).isEmpty()?"":" · "+Book.visible(o.card)),16,INK,false);
                if (!state.banks) badge(label,o.bank);
                stretch(label);
                text(line,Book.percent(o),21,TEAL,true);
                if (state.banks && !Book.visible(o.card).isEmpty()) text(item,Book.visible(o.card),14,MUTED,false);
                if (!Book.visible(o.condition).isEmpty()) text(item,Book.visible(o.condition),14,INK,true);
                String period=Book.compactPeriod(o,today);
                if (!period.isEmpty()) text(item,period,13,MUTED,false);
                // У одной ставки двигается и заголовок. В группе корзина относится только к одной карте.
                interactive(g.offers.size()==1 ? panel : item,o);
            }
        }
        if (count==0) {
            LinearLayout panel=card(results);
            if (state.saved.isEmpty()) {
                text(panel,"Какой картой платить?",20,INK,true);
                text(panel,"Выберите снимки здесь или в галерее нажмите «Поделиться» → «Кеша». Проверьте предложения перед сохранением.",16,MUTED,false);
            } else text(panel,state.query.isEmpty()?"Нет действующих предложений":"Нет действующих предложений по запросу",16,MUTED,false);
        }
        if (state.group!=null) return;
        if (!future.isEmpty()) {
            future.sort(Comparator.comparing(o->o.start));
            text(results,"Скоро ("+future.size()+")",17,INK,true).setPadding(0,dp(15),0,0);
            for (Offer o:future) inactive(o,false);
        }
        if (!expired.isEmpty()) {
            button(results,(state.expanded?"▴  ":"▾  ")+"Истёкшие ("+expired.size()+")",false,()->{
                if (state.expanded && state.selecting) {
                    state.selected.removeAll(expired);
                    updateSelection();
                }
                state.expanded=!state.expanded;
                renderOffers();
            });
            if (state.expanded) {
                expired.sort((a,b)->b.end.compareTo(a.end));
                for (Offer o:expired) inactive(o,true);
                if (!state.selecting && state.query.trim().isEmpty())
                    button(results,"Удалить все истёкшие ("+expired.size()+")",false,()->remove(expired,false,true));
            }
        }
    }

    private void inactive(Offer o,boolean past) {
        LinearLayout panel=card(results);
        if (past) panel.setBackground(shape(0xff282f38,16));
        int shade=past?0xffc1c6cb:INK;
        text(panel,(past?"Истекло "+Book.show(o.end):"С "+Book.show(o.start)),14,shade,false);
        LinearLayout line=row(panel);
        stretch(text(line,Book.name(o),17,shade,true));
        text(line,Book.percent(o),18,shade,true);
        text(panel,o.bank+(Book.visible(o.card).isEmpty()?"":" · "+Book.visible(o.card)),15,shade,false);
        if (!Book.visible(o.condition).isEmpty()) text(panel,Book.visible(o.condition),14,shade,false);
        interactive(panel,o);
    }

    private void interactive(LinearLayout item,Offer o) {
        item.setMinimumHeight(dp(48));
        item.setGravity(Gravity.CENTER_VERTICAL);
        if (state.selecting) {
            CheckBox mark=new CheckBox(this);
            LinearLayout content=column();
            while (item.getChildCount()>0) {
                View child=item.getChildAt(0);
                item.removeViewAt(0);
                content.addView(child);
            }
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.addView(mark,new LinearLayout.LayoutParams(dp(42),dp(48)));
            item.addView(content,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
            mark.setContentDescription(Book.name(o)+" · "+Book.account(o)+" · "+Book.percent(o));
            mark.setChecked(state.selected.contains(o));
            mark.setOnCheckedChangeListener((v,checked)->{
                if (checked) state.selected.add(o);
                else state.selected.remove(o);
                updateSelection();
            });

            item.setOnClickListener(v->mark.toggle());
            return;
        }
        item.setOnLongClickListener(v->{startSelecting(o);return true;});
        item.setOnClickListener(v->actions(o));
        OfferActions.swipe(item,()->remove(Collections.singletonList(o),false,false));
    }

    private Button removeSelected;

    private void updateSelection() {
        if (removeSelected==null) return;
        int n=state.selected.size();
        removeSelected.setText(getString(R.string.delete_count,n));
        removeSelected.setEnabled(n>0);
        removeSelected.setAlpha(n>0?1f:.45f);
    }

    private void startSelecting(Offer first) {
        state.selecting=true;
        if (first!=null) state.selected.add(first);
        redrawHere();
    }

    private void stopSelecting() {
        state.clearSelection();
        redrawHere();
    }

    private void badge(TextView label,String bank) {
        android.graphics.drawable.Drawable image=new android.graphics.drawable.BitmapDrawable(getResources(),BankIcon.of(this,bank));
        image.setBounds(0,0,dp(24),dp(24));
        label.setCompoundDrawables(image,null,null,null);
        label.setCompoundDrawablePadding(dp(7));
        label.setGravity(Gravity.CENTER_VERTICAL);
    }

    private Book.Order order() {
        return Book.Order.read(Store.prefs(this).getString("appOrder",""));
    }
    private void chooseOrder() {
        Book.Order[] values=Book.Order.values();
        String[] labels=new String[values.length];
        for (int i=0;i<values.length;i++) labels[i]=values[i].title;
        new ProtectedDialog(this).setTitle("Сортировка").setSingleChoiceItems(labels,order().ordinal(),(d,i)->{
            Store.prefs(this).edit().putString("appOrder",values[i].name()).apply();
            d.dismiss();
            draw();
        }).setNegativeButton("Отмена",null).show();
    }

    private void chooseWidget(AppWidgetManager manager) {
        WidgetVariant[] variants=WidgetVariant.values();
        String[] labels=new String[variants.length];
        for (int i=0;i<variants.length;i++) labels[i]=getString(variants[i].label);
        new ProtectedDialog(this).setTitle("Размер виджета").setItems(labels,(d,index)->{
            try {
                if (manager.isRequestPinAppWidgetSupported() && manager.requestPinAppWidget(variants[index].component(this),null,null)) return;
            } catch (IllegalStateException | SecurityException | IllegalArgumentException ignored) {
                // На некоторых оболочках закрепление доступно только с главного экрана.
            }
            toast("Выберите «"+labels[index]+"» в меню виджетов главного экрана");
        }).setNegativeButton("Отмена",null).show();
    }

    private static class ProtectedDialog extends AlertDialog.Builder {
        ProtectedDialog(Context context) { super(context); }
        @Override public AlertDialog create() {
            AlertDialog dialog=super.create();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            return dialog;
        }
    }

    private void actions(Offer o) {
        String[] options={"Изменить",o.end.isEmpty()?"Указать срок":"Продлить срок","Удалить"};
        new ProtectedDialog(this).setTitle(Book.name(o)+" · "+Book.percent(o))
                .setItems(options,(dialog,i)->{
                    if (i==0) edit(o,next->reviewOne(o,next));
                    else if (i==1) OfferActions.extend(this,o,next->{
                        if (!state.saved.contains(o)) { toast("Список изменился. Выберите предложение заново."); return; }
                        ArrayList<Offer> working=new ArrayList<>(state.saved);
                        working.remove(o);
                        new Merge(working,Collections.singletonList(next),o).advance();
                    });
                    else remove(Collections.singletonList(o),false,false);
                }).setNegativeButton("Отмена",null).show();
    }

    private void remove(List<Offer> selection,boolean all,boolean onlyExpired) {
        OfferActions.delete(this,selection,all,onlyExpired,()->{
            if (!state.saved.containsAll(selection) || (all && state.saved.size()!=selection.size())
                    || (onlyExpired && !new HashSet<>(OfferDates.expired(state.saved,LocalDate.now())).equals(new HashSet<>(selection)))) {
                toast("Список изменился. Проверьте выбор ещё раз.");
                return;
            }
            ArrayList<Offer> remaining=new ArrayList<>(state.saved);
            remaining.removeAll(selection);
            commit(remaining,"Удалено предложений — "+selection.size());
        });
    }

    private void reviewOne(Offer original,Offer next) {
        if (original!=null && !state.saved.contains(original)) {
            toast("Список изменился. Выберите предложение заново.");
            return;
        }
        state.editing=original;
        state.pages.clear();
        Reader.Page p=new Reader.Page("");
        p.imported=false;
        p.drafts.add(next);
        state.pages.add(p);
        state.screen=REVIEW;
        draw();
    }

    private void pick() {
        if (state.screen!=HOME) { finishReviewFirst(); return; }
        if (!openPicker(ScreenshotPicker.photoPicker())) pickFiles();
    }

    private void pickFiles() {
        if (openPicker(ScreenshotPicker.localPicker(Intent.ACTION_OPEN_DOCUMENT))
                || openPicker(ScreenshotPicker.localPicker(Intent.ACTION_GET_CONTENT))) return;
        toast("Нет приложения для выбора изображений");
    }

    private boolean openPicker(Intent intent) {
        if (intent==null) return false;
        try { startActivityForResult(intent,PICK); return true; }
        catch (ActivityNotFoundException | SecurityException ex) { return false; }
    }

    private void finishReviewFirst() {
        toast("Завершите или отмените текущее добавление снимков, затем повторите выбор");
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==PICK && result==RESULT_OK && state.saved!=null) startImport(data,false);
    }

    private void startImport(Intent data,boolean shared) {
        if (state.screen!=HOME) { finishReviewFirst(); return; }
        ScreenshotPicker.Selection selection=ScreenshotPicker.selection(data,shared);
        List<Uri> uris=selection.images();
        if (uris.isEmpty()) { toast("Не удалось открыть выбранные файлы"); return; }
        state.pages.clear();
        state.editing=null;
        state.clearSelection();
        state.count=uris.size();
        state.done=0;
        state.screen=WAIT;
        draw();
        if (selection.tooMany) toast("Обработаю первые "+ScreenshotPicker.LIMIT+" снимка. Остальные можно добавить позже.");
        else if (selection.invalid) toast("Некоторые файлы не удалось открыть. Остальные снимки обработаю.");
        process(getApplicationContext(),state,uris);
    }

    private static void process(Context c,State s,List<Uri> uris) {
        Handler main=new Handler(Looper.getMainLooper());
        new Thread(()->{
            try (Reader reader=new Reader(c)) {
                for (Uri uri:uris) {
                    if (s.cancelled) break;
                    Reader.Page page;
                    try { page=reader.read(c,uri); }
                    catch (Exception | OutOfMemoryError ex) { page=Reader.Page.failed("Не удалось прочитать изображение"); }
                    Reader.Page ready=page;
                    main.post(()->{ if (!s.cancelled) { s.pages.add(ready); s.done++; s.render(); } });
                }
            } catch (Exception | LinkageError | OutOfMemoryError ex) {
                main.post(()->{ if (!s.cancelled) s.pages.add(Reader.Page.failed("Не удалось запустить распознавание")); });
            }
            main.post(()->{ if (!s.cancelled) { s.screen=REVIEW; s.render(); } });
        },"LocalOCR").start();
    }

    private void redrawHere() {
        int y=scroll.getScrollY();
        draw();
        scroll.post(()->scroll.scrollTo(0,y));
    }

    private void choosePages() {
        if (state.pages.size()==1) {
            assign(state.pages);
            return;
        }
        LinearLayout l=column();
        l.setPadding(dp(18),dp(10),dp(18),dp(10));
        ScrollView s=new ScrollView(this);
        s.addView(l);
        List<CheckBox> selections=new ArrayList<>();
        text(l,"Отметьте части одного банка. Для разных карт можно повторить выбор отдельно.",15,MUTED,false);
        for (int i=0;i<state.pages.size();i++) {
            Reader.Page page=state.pages.get(i);
            String bank=Batch.common(page.drafts,false);
            String card=Batch.common(page.drafts,true);
            CheckBox box=new CheckBox(this);
            String name="№ "+(i+1)+"   "+(bank.isEmpty()?"Уточните банк":bank)
                    +(card.isEmpty()?"":" · "+card);
            StringBuilder labels=new StringBuilder();
            for (int j=0;j<Math.min(3,page.drafts.size());j++) {
                if (j>0) labels.append(", ");
                labels.append(page.drafts.get(j).category);
            }
            box.setText(getString(R.string.snapshot,name,labels.toString()));
            box.setEnabled(!page.drafts.isEmpty());
            box.setChecked(state.pages.size()==1 && box.isEnabled());
            box.setTextColor(INK);
            box.setTextSize(15);
            box.setPadding(dp(8),dp(10),0,dp(10));
            selections.add(box);
            l.addView(box);
        }
        AlertDialog dialog=new ProtectedDialog(this).setTitle("Снимки одного банка").setView(s)
                .setPositiveButton("Далее",null).setNegativeButton("Отмена",null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            List<Reader.Page> picked=new ArrayList<>();
            for(int i=0;i<selections.size();i++) if(selections.get(i).isChecked()) picked.add(state.pages.get(i));
            if (picked.isEmpty()) { toast("Отметьте нужные снимки"); return; }
            dialog.dismiss();
            assign(picked);
        });
    }

    private void assign(List<Reader.Page> pages) {
        List<Offer> entries=new ArrayList<>();
        for (Reader.Page page:pages) entries.addAll(page.drafts);
        LinearLayout l=column();
        l.setPadding(dp(18),dp(6),dp(18),dp(8));
        ScrollView s=new ScrollView(this);
        s.addView(l);
        text(l,"Снимков "+pages.size()+" · предложений "+entries.size(),16,TEAL,true);
        text(l,"Проверьте общую карту. Заполнятся только пустые поля карты и дат.",14,MUTED,false);
        EditText bank=bankField(l,Batch.common(entries,false));
        EditText card=field(l,"Карта",Batch.common(entries,true),"Можно оставить пустым");
        EditText from=field(l,"С какого дня","","ДД.ММ или ДД.ММ.ГГГГ");
        EditText to=field(l,"По какой день включительно","","ДД.ММ или ДД.ММ.ГГГГ");
        CheckBox correct=new CheckBox(this);
        correct.setText("Исправить уже указанный банк на всех выбранных снимках");
        correct.setTextColor(INK);
        if (entries.stream().anyMatch(a->!a.bank.isEmpty())) l.addView(correct);
        TextView error=text(l,"",15,RED,true);
        AlertDialog dialog=new ProtectedDialog(this).setTitle("Общие данные").setView(s)
                .setPositiveButton("Применить",null).setNegativeButton(state.pages.size()==1?"Отмена":"Назад",(d,w)->{if (state.pages.size()>1) choosePages();}).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                List<Offer> next=Batch.applied(entries,bank.getText().toString(),card.getText().toString(),
                        from.getText().toString(),to.getText().toString(),correct.isChecked());
                int i=0;
                for (Reader.Page page:pages) for (int j=0;j<page.drafts.size();j++) page.drafts.set(j,next.get(i++));
                dialog.dismiss();
                redrawHere();
                toast("Обновлены черновики · "+next.size());
            } catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
                s.post(()->s.fullScroll(View.FOCUS_DOWN));
            }
        });
    }

    private final Map<Offer,DraftRow> draftViews=new IdentityHashMap<>();

    private void divider(LinearLayout parent) {
        View line=new View(this);
        line.setBackgroundColor(0x45698ca6);
        parent.addView(line,new LinearLayout.LayoutParams(MATCH_PARENT,1));
    }

    private void review() {
        LinearLayout bar=row(body);
        stretch(text(bar,"Проверка",23,INK,true));
        icon(bar,"×","Отменить добавление",this::onBackPressed);
        text(body,"Для правки нажмите на категорию, банк или ставку.",14,MUTED,false);
        if (state.editing==null && state.pages.stream().anyMatch(page->page.imported && !page.drafts.isEmpty()))
            button(body,state.pages.size()==1?"Банк и карта для всех строк":"Банк и карта для группы снимков",false,this::choosePages);
        List<String> names=BankNames.options(this,state.saved);
        int n=0, index=0;
        for (Reader.Page p:state.pages) {
            index++;
            if (p.imported) {
                LinearLayout header=row(body);
                stretch(text(header,"Снимок "+index,16,INK,true));
                if (!p.text.isEmpty()) {
                    Button source=button(header,"Текст",false,()->showRaw(p.text));
                    source.setLayoutParams(new LinearLayout.LayoutParams(dp(82),WRAP_CONTENT));
                    source.setBackgroundResource(android.R.drawable.list_selector_background);
                }
            }
            if (!p.error.isEmpty()) text(body,p.error,15,WARN,false);
            else if (p.drafts.isEmpty()) text(body,"Нет предложений. Добавьте вручную или пропустите снимок.",15,WARN,false);
            for (Offer o:p.drafts) {
                n++;
                divider(body);
                DraftRow draft=new DraftRow(this,o,names,p.drafts,this::redrawHere,
                        state.editing!=null?null:()->{p.drafts.remove(o);redrawHere();});
                draftViews.put(o,draft);
                body.addView(draft,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
            }
            divider(body);
            if (state.editing==null) button(body,"+ Ещё предложение",false,()->{
                Offer added=new Offer();
                added.bank=Batch.common(p.drafts,false);
                p.drafts.add(added);
                redrawHere();
                DraftRow item=draftViews.get(added);
                item.post(()->item.focusTitle());
            });
        }
        if (n>0) button(footer,"Сохранить ("+n+")",true,this::save);
        else button(footer,"Отменить",false,this::onBackPressed);
    }

    private void showRaw(String raw) {
        TextView t=new TextView(this);
        t.setText(raw);
        t.setTextColor(INK);
        t.setTextSize(17);
        t.setTextIsSelectable(true);
        t.setPadding(dp(20),dp(10),dp(20),dp(10));
        ScrollView s=new ScrollView(this);
        s.addView(t);
        new ProtectedDialog(this).setTitle("Распознанный текст").setView(s)
                .setPositiveButton("Закрыть",null).show();
    }

    private EditText field(LinearLayout l,String label,String value,String hint) {
        return field(l,new EditText(this),label,value,hint);
    }

    private EditText bankField(LinearLayout l,String value) {
        AutoCompleteTextView bank=new AutoCompleteTextView(this) {
            @Override public boolean enoughToFilter() { return true; }
        };
        field(l,bank,"Банк",value,"Выберите или введите название");
        bank.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        ArrayAdapter<String> adapter=BankNames.adapter(this,state.saved);
        bank.setAdapter(adapter);
        bank.setOnClickListener(v->{
            if (bank.isPopupShowing()) return;
            String query=bank.getText().toString();
            adapter.getFilter().filter(query,count->{
                if (count>0 && bank.hasFocus() && bank.hasWindowFocus()
                        && query.contentEquals(bank.getText())) bank.showDropDown();
            });
        });
        return bank;
    }

    private EditText field(LinearLayout l,EditText e,String label,String value,String hint) {
        text(l,label,13,TEAL,true);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setText(value);
        e.setTextColor(INK);
        e.setTextSize(16);
        e.setHint(hint);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        l.addView(e,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        return e;
    }
    private void edit(Offer original,java.util.function.Consumer<Offer> apply) {
        OfferEditor.show(this,state.saved,original,apply);
    }

    private void save() {
        List<Offer> incoming=new ArrayList<>();
        int index=0;
        for (Reader.Page p:state.pages) {
            index++;
            for (Offer o:p.drafts) {
                try {
                    Offer checked=OfferEditor.validated(o);
                    checked.ocrOriginal="";
                    incoming.add(checked);
                }
                catch (IllegalArgumentException e) {
                    DraftRow invalid=draftViews.get(o);
                    if (invalid!=null) invalid.invalid(e.getMessage());
                    toast("Снимок "+index+" · "+o.category+"\n"+e.getMessage());
                    return;
                }
            }
        }
        if (incoming.isEmpty()) return;
        ArrayList<Offer> working=new ArrayList<>(state.saved);
        if (state.editing!=null && !working.remove(state.editing)) { toast("Список изменился. Откройте предложение ещё раз."); return; }
        new Merge(working,incoming,state.editing).advance();
    }

    private final class Merge {
        final ArrayList<Offer> working;
        final List<Offer> incoming;
        int pos, skipped;
        final Offer original;
        final List<Offer> base=new ArrayList<>(state.saved);
        Merge(ArrayList<Offer> working,List<Offer> incoming,Offer original) {
            this.original=original;
            this.working=working;
            this.incoming=incoming;
        }
        void advance() {
            while (pos<incoming.size()) {
                Offer next=incoming.get(pos++);
                List<Offer> conflicts=Book.clashes(working,next);
                if (conflicts==null) { skipped++; continue; }
                if (!conflicts.isEmpty()) { resolve(next,conflicts,0,new ArrayList<>()); return; }
                working.add(next);
            }
            if (!base.equals(state.saved)) { toast("Список изменился. Проверьте предложения ещё раз."); return; }
            commit(working,"Всего сохранено "+working.size()+(skipped>0?" · пропущено "+skipped:""));
        }
        void resolve(Offer next,List<Offer> clashes,int i,List<Offer> replace) {
            if (i==clashes.size()) {
                working.removeAll(replace);
                working.add(next);
                advance();
                return;
            }
            Offer previous=clashes.get(i);
            String prompt="Уже есть\n"+Book.describe(previous)+"\n\nНовое\n"+Book.describe(next)
                    +"\n\nПроверьте карту и условия. Замена удалит прежнюю запись целиком.";
            new ProtectedDialog(MainActivity.this).setTitle("Предложения пересекаются")
                    .setMessage(prompt)
                    .setPositiveButton("Заменить",(d,w)->{replace.add(previous);resolve(next,clashes,i+1,replace);})
                    .setNegativeButton("Пропустить",(d,w)->{
                        if (original!=null) working.add(original);
                        skipped++;
                        advance();
                    })
                    .setNeutralButton("Оба",(d,w)->resolve(next,clashes,i+1,replace)).show();
        }
    }

    private void commit(ArrayList<Offer> list,String confirmation) {
        try {
            if (!sameContents(Store.load(this),state.saved)) {
                toast("Список изменился в другом окне. Проверьте предложения ещё раз.");
                state.clearSelection();
                state.saved=Store.load(this);
                state.editing=null;
                draw();
                return;
            }
        } catch (IllegalStateException ex) { toast(ex.getMessage()); return; }
        if (!Store.save(this,list)) { toast("Ошибка сохранения. Проверьте свободное место"); return; }
        state.saved=list;
        CashWidget.refresh(this);
        toast(confirmation);
        discard();
    }

    private static boolean sameContents(List<Offer> a,List<Offer> b) {
        if (a.size()!=b.size()) return false;
        for (int i=0;i<a.size();i++) if (!a.get(i).program.equals(b.get(i).program) || !Book.describe(a.get(i)).equals(Book.describe(b.get(i)))) return false;
        return true;
    }

    private void discard() {
        state.cancelled=true;
        state.owner=null;
        State fresh=new State();
        fresh.owner=this;
        fresh.saved=state.saved;
        fresh.banks=state.banks;
        state=fresh;
        draw();
    }
    @Override public void onBackPressed() {
        if (state.screen==REVIEW) new ProtectedDialog(this).setTitle("Отменить изменения?")
                .setMessage("Черновики не сохранятся.")
                .setPositiveButton("Отменить изменения",(d,w)->discard())
                .setNegativeButton("Продолжить проверку",null).show();
        else if (state.screen==WAIT) discard();
        else if (state.selecting) stopSelecting();
        else if (state.group!=null) { state.group=null; draw(); }
        else super.onBackPressed();
    }
}
