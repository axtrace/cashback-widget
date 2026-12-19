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
    private static final int INK=0xff142c4b, TEAL=0xff006b57, LIGHT=0xffd9f6eb, MUTED=0xff4a627d,
            WHITE=0xffffffff, WARN=0xff974213, RED=0xffae2759, PICK=54;
    private static final int HOME=0, REVIEW=1, WAIT=2;
    private LinearLayout body, footer;
    private ScrollView scroll;
    private State state;

    // В памяти остаются только текст и редактируемые поля. При уничтожении процесса они исчезнут.
    private static final class State {
        MainActivity owner;
        int screen, done, count;
        boolean banks;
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
            new AlertDialog.Builder(this).setMessage(ex.getMessage()).setCancelable(false)
                    .setPositiveButton("Закрыть",(d,w)->finish()).show();
            return;
        }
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
            try { int y=scroll==null ? 0 : scroll.getScrollY(); state.saved = Store.load(this); draw(); scroll.post(()->scroll.scrollTo(0,y)); }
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
        l.setBackground(shape(WHITE,18));
        l.setPadding(dp(15),dp(10),dp(15),dp(10));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin = dp(10);
        parent.addView(l,p);
        return l;
    }
    private TextView text(LinearLayout parent,String value,int size,int color,boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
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
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary?WHITE:TEAL);
        b.setBackground(shape(primary?TEAL:LIGHT,15));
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
        // Разрешаем снимок только стартовой страницы без данных.
        if (state.screen==HOME && state.group==null && state.saved.isEmpty() && state.pages.isEmpty())
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root = column();
        root.setFitsSystemWindows(true);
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

    private void home() {
        if (state.group!=null) {
            text(body,state.group,30,INK,true);
            button(body,"← Все предложения",false,()->{state.group=null; draw();});
        } else {
            android.content.res.Configuration config=getResources().getConfiguration();
            boolean stacked=config.screenWidthDp<320*config.fontScale;
            LinearLayout header=stacked?body:row(body);
            TextView title=text(header,"Кеша",29,INK,true);
            android.graphics.drawable.Drawable icon=getDrawable(R.drawable.icon);
            icon.setBounds(0,0,dp(43),dp(43));
            title.setCompoundDrawables(icon,null,null,null);
            title.setCompoundDrawablePadding(dp(9));
            title.setGravity(Gravity.CENTER_VERTICAL);
            if (!stacked) stretch(title);
            button(header,getString(R.string.feedback),false,
                    ()->startActivity(new Intent(this,FeedbackActivity.class)));
            LinearLayout tabs = row(body);
            button(tabs,"Категории",!state.banks,()->{state.banks=false;draw();});
            button(tabs,"Банки",state.banks,()->{state.banks=true;draw();});
            LinearLayout settings=row(body);
            Button order=button(settings,"↕  "+order().title,false,this::chooseOrder);
            order.setContentDescription("Сортировка · "+order().title);
            order.setTextSize(14);
            order.setBackground(shape(0xffe6eefb,13));
            order.setTextColor(INK);
            Button updates=button(settings,UpdateActivity.label(this),false,
                    ()->startActivity(new Intent(this,UpdateActivity.class)));
            updates.setTextSize(14);
            updates.setTextColor(0xff99315e);
            updates.setBackground(shape(0xfffce6f0,13));
        }
        LocalDate today = LocalDate.now();
        List<Book.Group> groups = Book.groups(state.saved,state.banks,today,order());
        int count=0;
        for (Book.Group g : groups) {
            if (state.group!=null && !Book.key(state.group).equals(Book.key(g.name))) continue;
            count++;
            LinearLayout panel = card(body);
            if (state.group==null) {
                TextView heading=text(panel,g.name,19,INK,true);
                if (state.banks) badge(heading,g.name);
            }
            for (Offer o : g.offers) {
                LinearLayout item = column();
                panel.addView(item,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
                item.setPadding(0,dp(4),0,dp(5));
                LinearLayout line = row(item);
                TextView label=text(line,state.banks?Book.name(o):
                        o.bank+(Book.visible(o.card).isEmpty()?"":" · "+Book.visible(o.card)),16,INK,false);
                if (!state.banks) badge(label,o.bank);
                stretch(label);
                text(line,Book.percent(o),22,TEAL,true);
                if (state.banks && !Book.visible(o.card).isEmpty()) text(item,Book.visible(o.card),14,MUTED,false);
                if (!Book.visible(o.condition).isEmpty()) text(item,Book.visible(o.condition),14,WARN,true);
                String period=Book.compactPeriod(o,today);
                if (!period.isEmpty()) text(item,period,13,MUTED,false);
                item.setOnClickListener(v -> actions(o));
            }
        }
        if (count==0) {
            LinearLayout panel = card(body);
            text(panel,state.saved.isEmpty()?"Какой картой платить?":"Сейчас нет активных предложений",20,INK,true);
            text(panel,"Выберите снимки здесь или в галерее нажмите «Поделиться» → «Кеша». Проверьте предложения перед сохранением.",16,MUTED,false);
            if (state.saved.isEmpty() && state.group==null) {
                LinearLayout demo=card(body);
                demo.setBackground(shape(0xff172841,18));
                text(demo,"Пример виджета",13,0xffffd66b,true);
                String[][] sample={{"Все покупки","1%","Т-Банк"},{"Супермаркеты","10%","Яндекс Пэй"},{"Аптеки","7,5%","Сбер"}};
                for (String[] row:sample) {
                    LinearLayout line=row(demo);
                    stretch(text(line,row[0],16,WHITE,false));
                    TextView rate=text(line,row[1],16,WHITE,true);
                    android.graphics.drawable.Drawable bank=new android.graphics.drawable.BitmapDrawable(getResources(),BankIcon.of(this,row[2]));
                    bank.setBounds(0,0,dp(22),dp(22));
                    rate.setCompoundDrawables(null,null,bank,null);
                    rate.setCompoundDrawablePadding(dp(9));
                    rate.setGravity(Gravity.CENTER_VERTICAL);
                }
            }
        } else text(body,"Нажмите на предложение, чтобы изменить или удалить его.",14,MUTED,false);
        if (state.group==null) {
            LinearLayout inactive = null;
            for (Offer o : state.saved) if (!Book.active(o,today)) {
                if (inactive==null) {
                    inactive = card(body);
                    text(inactive,"Вне срока действия",18,MUTED,true);
                }
                TextView t=text(inactive,(Book.before(o.end,today.toString())?"Истекло":"Скоро")+" · "+Book.describe(o),15,MUTED,false);
                t.setPadding(0,dp(10),0,dp(10));
                t.setOnClickListener(v->actions(o));
            }
            LinearLayout widget=card(body);
            text(widget,"На главном экране",18,INK,true);
            text(widget,"В списке виджетов выберите «Кеша» и размер. В меню ⋯ можно изменить масштаб, порядок категорий и банк для каждого виджета.",15,MUTED,false);
            AppWidgetManager mgr=AppWidgetManager.getInstance(this);
            if (mgr.isRequestPinAppWidgetSupported())
                button(widget,"Добавить виджет",false,()->chooseWidget(mgr));
        }
        text(body,"Снимки распознаются на телефоне. Снимки, текст и сведения о банках и картах остаются на устройстве. Интернет используется только для проверки и загрузки обновлений.",13,MUTED,false);
        Button choose=button(footer,"Выбрать скриншоты",true,this::pick);
        choose.setTooltipText("Удерживайте, чтобы выбрать через «Файлы»");
        choose.setOnLongClickListener(v->{ pickFiles(); return true; });
        button(footer,"Добавить вручную",false,()->edit(new Offer(),o->{
            state.editing=null;
            state.pages.clear();
            Reader.Page p=new Reader.Page("");
            p.imported=false;
            p.drafts.add(o);
            state.pages.add(p);
            state.screen=REVIEW;
            draw();
        }));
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
        new AlertDialog.Builder(this).setTitle("Сортировка").setSingleChoiceItems(labels,order().ordinal(),(d,i)->{
            Store.prefs(this).edit().putString("appOrder",values[i].name()).apply();
            d.dismiss();
            draw();
        }).setNegativeButton("Отмена",null).show();
    }

    private void chooseWidget(AppWidgetManager manager) {
        WidgetVariant[] variants=WidgetVariant.values();
        String[] labels=new String[variants.length];
        for (int i=0;i<variants.length;i++) labels[i]=getString(variants[i].label);
        new AlertDialog.Builder(this).setTitle("Размер виджета").setItems(labels,(d,index)->{
            try {
                if (manager.requestPinAppWidget(variants[index].component(this),null,null)) return;
            } catch (IllegalStateException | SecurityException | IllegalArgumentException ignored) {
                // На некоторых оболочках закрепление доступно только с главного экрана.
            }
            toast("Выберите «"+labels[index]+"» в меню виджетов главного экрана");
        }).setNegativeButton("Отмена",null).show();
    }

    private void actions(Offer o) {
        new AlertDialog.Builder(this).setTitle(o.category).setMessage(Book.describe(o))
            .setPositiveButton("Изменить",(d,w)->edit(o,next->{
                state.editing=o;
                state.pages.clear();
                Reader.Page p=new Reader.Page("");
                p.imported=false;
                p.drafts.add(next);
                state.pages.add(p);
                state.screen=REVIEW;
                draw();
            }))
            .setNeutralButton("Удалить",(d,w)->new AlertDialog.Builder(this)
                .setTitle("Удалить предложение?").setMessage(Book.describe(o))
                .setPositiveButton("Удалить",(a,b)->{
                    ArrayList<Offer> list=new ArrayList<>(state.saved);
                    list.remove(o);
                    commit(list,"Предложение удалено");
                }).setNegativeButton("Отмена",null).show())
            .setNegativeButton("Закрыть",null).show();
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
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Снимки одного банка").setView(s)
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
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Общие данные").setView(s)
                .setPositiveButton("Применить",null).setNegativeButton("Назад",(d,w)->choosePages()).create();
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

    private void review() {
        text(body,"Проверка",28,INK,true);
        text(body,"Сверьте банк, карту, ставки и ограничения. Если конец срока неизвестен, предложение останется в виджете до ручного изменения.",15,MUTED,false);
        if (state.editing==null && state.pages.stream().anyMatch(page->page.imported && !page.drafts.isEmpty()))
            button(footer,"Банк и карта для группы снимков",false,this::choosePages);
        int n=0, index=0;
        for (Reader.Page p:state.pages) {
            index++;
            if (p.imported) {
                LinearLayout header=row(body);
                stretch(text(header,"Снимок "+index,19,INK,true));
                if (!p.text.isEmpty()) {
                    Button source=button(header,"Текст",false,()->showRaw(p.text));
                    source.setLayoutParams(new LinearLayout.LayoutParams(dp(96),WRAP_CONTENT));
                }
            }
            if (!p.error.isEmpty()) text(body,p.error,15,WARN,false);
            else if (p.drafts.isEmpty()) text(body,"Нет распознанных предложений. Добавьте вручную или пропустите снимок.",15,WARN,false);
            for (Offer o:p.drafts) {
                n++;
                LinearLayout l=card(body);
                LinearLayout top=row(l);
                stretch(text(top,Book.name(o),18,INK,true));
                text(top,Book.percent(o),22,TEAL,true);
                text(l,o.bank.isEmpty()?"Укажите банк · "+o.card:Book.account(o),16,o.bank.isEmpty()?RED:INK,false);
                if (!o.condition.isEmpty()) text(l,o.condition,15,WARN,true);
                text(l,Book.period(o),14,o.end.isEmpty()?WARN:MUTED,false);
                LinearLayout options=row(l);
                button(options,"Изменить",false,()->edit(o,replacement->{
                    p.drafts.set(p.drafts.indexOf(o),replacement);
                    if (o.bank.isEmpty() && p.drafts.stream().anyMatch(a->a.bank.isEmpty()))
                        new AlertDialog.Builder(this).setTitle("Один банк на снимке?")
                                .setMessage("Заполнить пустые поля банка на этом снимке значением «"+replacement.bank+"»?")
                                .setPositiveButton("Заполнить",(d,w)->{
                                    for (Offer a:p.drafts) if (a.bank.isEmpty()) a.bank=replacement.bank;
                                    redrawHere();
                                }).setNegativeButton("Только здесь",null).show();
                    redrawHere();
                }));
                if (state.editing==null) button(options,"Убрать",false,()->{p.drafts.remove(o);redrawHere();});
            }
            if (state.editing==null) button(body,"+ Ещё предложение",false,()->edit(new Offer(),o->{p.drafts.add(o);redrawHere();}));
        }
        if (n>0) button(footer,"Сохранить ("+n+")",true,this::save);
        button(footer,"Отменить",false,this::onBackPressed);
    }

    private void showRaw(String raw) {
        TextView t=new TextView(this);
        t.setText(raw);
        t.setTextSize(17);
        t.setTextIsSelectable(true);
        t.setPadding(dp(20),dp(10),dp(20),dp(10));
        ScrollView s=new ScrollView(this);
        s.addView(t);
        new AlertDialog.Builder(this).setTitle("Распознанный текст").setView(s)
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
        ScrollView s=new ScrollView(this);
        LinearLayout l=column();
        l.setPadding(dp(18),dp(8),dp(18),dp(8));
        s.addView(l);
        EditText bank=bankField(l,original.bank);
        EditText card=field(l,"Карта, если известна",original.card,"Название или последние 4 цифры");
        text(l,"Тип предложения",13,TEAL,true);
        String[] kinds={"Категория","Партнёр","Сервис"};
        Spinner kind=new Spinner(this);
        kind.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));
        kind.setSelection(Math.max(0,Arrays.asList(kinds).indexOf(original.kind)));
        l.addView(kind,new LinearLayout.LayoutParams(MATCH_PARENT,dp(48)));
        EditText category=field(l,"Название",original.category,"Супермаркеты");
        EditText rate=field(l,"Кэшбэк, %",original.rate.replace('.',','),"Например, 5 или 2,5");
        EditText terms=field(l,"Особые условия",original.condition,"Лимит, способ оплаты, магазин");
        terms.setSingleLine(false);
        terms.setMaxLines(5);
        EditText from=field(l,"С какого дня",Book.show(original.start),"ДД.ММ или ДД.ММ.ГГГГ");
        EditText to=field(l,"По какой день включительно",Book.show(original.end),"ДД.ММ или ДД.ММ.ГГГГ");
        TextView error=text(l,"",15,RED,true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Предложение").setView(s)
                .setPositiveButton("Готово",null).setNegativeButton("Отмена",null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            Offer o=new Offer();
            o.kind=kinds[kind.getSelectedItemPosition()];
            o.bank=bank.getText().toString();
            o.card=card.getText().toString();
            o.category=category.getText().toString();
            o.rate=rate.getText().toString();
            o.condition=terms.getText().toString();
            o.start=from.getText().toString();
            o.end=to.getText().toString();
            try {
                o=Book.validated(o);
                if (!o.end.isEmpty()) o.condition=o.condition.replaceFirst("(?: · )?В [а-яё]+ · уточните год$","");
            }
            catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
                s.post(()->s.fullScroll(View.FOCUS_DOWN));
                return;
            }
            dialog.dismiss();
            apply.accept(o);
        });
    }

    private void save() {
        List<Offer> incoming=new ArrayList<>();
        int index=0;
        for (Reader.Page p:state.pages) {
            index++;
            for (Offer o:p.drafts) {
                try { incoming.add(Book.validated(o)); }
                catch (IllegalArgumentException e) {
                    toast("Снимок "+index+" · "+o.category+"\n"+e.getMessage());
                    return;
                }
            }
        }
        if (incoming.isEmpty()) return;
        ArrayList<Offer> working=new ArrayList<>(state.saved);
        if (state.editing!=null) working.remove(state.editing);
        new Merge(working,incoming).advance();
    }

    private final class Merge {
        final ArrayList<Offer> working;
        final List<Offer> incoming;
        int pos, skipped;
        Merge(ArrayList<Offer> working,List<Offer> incoming) {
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
            new AlertDialog.Builder(MainActivity.this).setTitle("Предложения пересекаются")
                    .setMessage(prompt)
                    .setPositiveButton("Заменить",(d,w)->{replace.add(previous);resolve(next,clashes,i+1,replace);})
                    .setNegativeButton("Пропустить",(d,w)->{
                        if (state.editing!=null) working.add(state.editing);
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
        for (int i=0;i<a.size();i++) if (!Book.describe(a.get(i)).equals(Book.describe(b.get(i)))) return false;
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
        if (state.screen==REVIEW) new AlertDialog.Builder(this).setTitle("Отменить изменения?")
                .setMessage("Черновики не сохранятся.")
                .setPositiveButton("Отменить изменения",(d,w)->discard())
                .setNegativeButton("Продолжить проверку",null).show();
        else if (state.screen==WAIT) discard();
        else if (state.group!=null) { state.group=null; draw(); }
        else super.onBackPressed();
    }
}
