package ru.cashback.widget;

import android.app.Instrumentation;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.*;

public final class LocalProbe extends Instrumentation {
    private boolean logos, export, updates, online, status;
    @Override public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        logos=bundle!=null && "logos".equals(bundle.getString("mode"));
        export=bundle!=null && "true".equals(bundle.getString("previews"));
        online=bundle!=null && "online".equals(bundle.getString("mode"));
        status=bundle!=null && "status".equals(bundle.getString("mode"));
        updates=bundle!=null && "updates".equals(bundle.getString("mode"));
        start();
    }
    private void verify(Reader reader,String file,String bank,String card,String expected) throws Exception {
        try (InputStream input=getContext().getAssets().open(file+".png")) {
            Reader.Page page=reader.scan(BitmapFactory.decodeStream(input));
            List<String> actual=new ArrayList<>();
            for (Offer o:page.drafts) {
                if (!bank.equals(o.bank) || !card.equals(o.card) || !"2028-01-15".equals(o.end))
                    throw new AssertionError("Проверьте банк, карту и дату в примере "+file);
                actual.add(o.category+" "+o.rate+(o.condition.isEmpty()?"":" "+o.condition));
            }
            if (!String.join("|",actual).equals(expected)) throw new AssertionError("Результат "+file+" · "+actual);
        }
    }

    private void verifyWidgets() {
        Context c=getTargetContext();
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        Map<ComponentName,AppWidgetProviderInfo> providers=new HashMap<>();
        for (AppWidgetProviderInfo info:manager.getInstalledProvidersForPackage(
                c.getPackageName(),android.os.Process.myUserHandle())) providers.put(info.provider,info);
        if (providers.size()!=4 || WidgetVariant.values().length!=4)
            throw new AssertionError("Ожидалось четыре провайдера виджета");
        Set<Integer> previews=new HashSet<>();
        Set<Integer> placed=new HashSet<>();
        for (WidgetVariant variant:WidgetVariant.values()) {
            AppWidgetProviderInfo info=providers.get(variant.component(c));
            int cols=variant==WidgetVariant.SMALL?2:4;
            int rows=variant==WidgetVariant.STANDARD?3:variant==WidgetVariant.LARGE?4:2;
            if (info==null || !info.loadLabel(c.getPackageManager()).equals("Кеша "+cols+"×"+rows)
                    || info.resizeMode!=AppWidgetProviderInfo.RESIZE_BOTH
                    || !previews.add(info.previewImage) || info.loadPreviewImage(c,0)==null)
                throw new AssertionError("Название, превью или изменение размера "+variant);
            if (Build.VERSION.SDK_INT>=31 && (info.targetCellWidth!=cols || info.targetCellHeight!=rows
                    || info.previewLayout==0)) throw new AssertionError("Размер или макет "+variant);
            for (int id:manager.getAppWidgetIds(info.provider)) placed.add(id);
        }
        if (!placed.equals(new HashSet<>(CashWidget.ids(c))))
            throw new AssertionError("Пропущен размещённый виджет");
        if (CashWidget.capacity(110)!=0 || CashWidget.capacity(146)!=1
                || CashWidget.capacity(250)!=3 || CashWidget.capacity(292)!=4)
            throw new AssertionError("Число вкладок для узких и широких размеров");
    }

    private void verifySharing() {
        String unique="dictionary-test-"+UUID.randomUUID();
        Context c=new ContextWrapper(getTargetContext()) {
            @Override public SharedPreferences getSharedPreferences(String name,int mode) {
                return getBaseContext().getSharedPreferences(unique,mode);
            }
        };
        try {
            String name="Химчистки";
            if (CategorySharing.participationEnabled(c) || CategorySharing.draftIntent(c,name)!=null
                    || CategorySharing.draftClip(c,name)!=null) throw new AssertionError("Нет согласия");
            CategorySharing.setParticipationEnabled(c,true);
            Intent empty=CategorySharing.draftIntent(c,name);
            ClipData clip=CategorySharing.draftClip(c,name);
            if (empty==null || !Intent.ACTION_VIEW.equals(empty.getAction()) || empty.getExtras()!=null
                    || empty.getClipData()!=null || !"https://github.com/axtrace/cashback-widget/issues/new".equals(empty.getDataString())
                    || clip==null || clip.getItemCount()!=1 || !name.contentEquals(clip.getItemAt(0).getText()))
                throw new AssertionError("Проверьте пустую форму и отдельный текст для буфера");
            for (String invalid:new String[]{"Sber","1234","Карта 2981","Текст\nснимка","https://example.org"})
                if (CategorySharing.draftIntent(c,invalid)!=null || CategorySharing.draftClip(c,invalid)!=null)
                    throw new AssertionError("Обнаружены посторонние данные");
            CategorySharing.setParticipationEnabled(c,false);
            if (CategorySharing.draftIntent(c,name)!=null || CategorySharing.draftClip(c,name)!=null)
                throw new AssertionError("Разрешение отозвано");
        } finally { getTargetContext().deleteSharedPreferences(unique); }
    }

    private void verifyFeedback() {
        Intent group=FeedbackActivity.communityIntent();
        if (!Intent.ACTION_VIEW.equals(group.getAction()) || group.getExtras()!=null || group.getClipData()!=null
                || !"https://t.me/keshaback_group".equals(group.getDataString()))
            throw new AssertionError("В ссылке сообщества недопустимы параметры");
        Intent share=FeedbackActivity.shareIntent("Мой отзыв");
        if (!Intent.ACTION_SEND.equals(share.getAction()) || !"text/plain".equals(share.getType())
                || share.getData()!=null || share.getClipData()!=null || share.getComponent()!=null
                || share.getExtras().size()!=1 || !"Мой отзыв".equals(share.getStringExtra(Intent.EXTRA_TEXT)))
            throw new AssertionError("В отзыве должен быть только введённый текст");
        String url="https://github.com/axtrace/cashback-widget/issues/new";
        String message="Счёт + 5% & #1?\nОтзыв / ё = 💡 &title=пример";
        Intent view=FeedbackActivity.issueIntent(message);
        android.net.Uri uri=view.getData();
        if (!Intent.ACTION_VIEW.equals(view.getAction()) || uri==null || view.getExtras()!=null
                || view.getClipData()!=null || view.getComponent()!=null
                || !url.equals(uri.buildUpon().clearQuery().build().toString())
                || !uri.getQueryParameterNames().equals(Collections.singleton("body"))
                || !uri.getQueryParameters("body").equals(Collections.singletonList(message)))
            throw new AssertionError("Текст изменился при кодировании ссылки на отзыв");
        String longMessage=String.join("",Collections.nCopies(320,"я"));
        Intent blank=FeedbackActivity.issueIntent(longMessage);
        if (!Intent.ACTION_VIEW.equals(blank.getAction()) || !url.equals(blank.getDataString())
                || blank.getExtras()!=null || blank.getClipData()!=null)
            throw new AssertionError("Длинный отзыв должен открывать пустую форму без передачи текста");
        if (getTargetContext().checkSelfPermission(android.Manifest.permission.INTERNET)
                !=PackageManager.PERMISSION_GRANTED) throw new AssertionError("Нет доступа к обновлениям");
        for (String p : new String[]{"android.permission.READ_MEDIA_IMAGES","android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.MANAGE_EXTERNAL_STORAGE","android.permission.WRITE_EXTERNAL_STORAGE"})
            if (getTargetContext().checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED)
                throw new AssertionError("Приложение запросило общий доступ к файлам");
    }

    // Образец для документации. Только заранее перечисленные названия.
    private void exportLogos() {
        String[] names={"ОТП Банк","МКБ","Т-Банк","ВТБ","Уралсиб","Совкомбанк","МТС Деньги",
                "Газпромбанк","ПСБ","Альфа-Банк","Рокетбанк","Ozon Банк","Сбербанк","Яндекс Пэй",
                "МТС Банк","Север"};
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(1024,728,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c=new android.graphics.Canvas(image);
        c.drawColor(0xff142039);
        android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xfffafaff);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTextSize(29);
        for (int i=0;i<names.length;i++) {
            int x=128+256*(i%4), y=29+176*(i/4);
            c.drawBitmap(BankIcon.of(getTargetContext(),names[i]),x-48,y,null);
            c.drawText(names[i],x,y+129,p);
        }
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes);
        String data=android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
        for(int i=0;i<data.length();i+=3000) {
            Bundle part=new Bundle();
            part.putString("png",data.substring(i,Math.min(i+3000,data.length())));
            sendStatus(1,part);
        }
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try (Reader reader=new Reader(getTargetContext())) {
            if (logos) {
                exportLogos();
                finish(-1,result);
                return;
            }
            if (online) {
                String current=UpdateStore.installed(getTargetContext());
                UpdateSource source=new UpdateSource(java.net.URL::openConnection);
                UpdateSource.Release latest=source.latest("1.2");
                if (latest==null) throw new AssertionError("Нет ожидаемого выпуска");
                java.io.File file=java.io.File.createTempFile("update-probe-", ".apk",getTargetContext().getCacheDir());
                try {
                    try (java.io.FileOutputStream out=new java.io.FileOutputStream(file)) { source.download(latest,out); }
                    if (!latest.hash.equals(UpdateStore.sha256(file))) throw new AssertionError("Хеш загруженного APK");
                } finally { file.delete(); }
                result.putString("stable",latest.version+" "+latest.size+" "+latest.hash);
                if (source.latest(latest.version)!=null) throw new AssertionError("Повтор версии");
                result.putString("installed",current+" "+(source.latest(current)==null?"current":"newer available"));
                finish(-1,result);
                return;
            }
            if (status) {
                Context c=getTargetContext();
                java.io.File prefs=new java.io.File(c.getApplicationInfo().dataDir,"shared_prefs/cashback.xml");
                if (prefs.exists()) result.putString("prefs",UpdateStore.sha256(prefs));
                result.putString("state","offers="+Store.load(c).size()+" widgetIds="+CashWidget.ids(c));
                finish(-1,result);
                return;
            }
            if (updates) {
                result.putString("updates",UpdateProbe.run(getContext(),getTargetContext()));
                finish(-1,result);
                return;
            }
            result.putString("ocrDraft",OcrDraftProbe.verify(this));
            verifySharing();
            result.putString("dictionary","off, consent, isolated clip, empty GitHub URL, rejection, revocation OK");
            result.putString("editor",OfferEditorProbe.verify());
            PickerProbe.verify(getTargetContext());
            result.putString("picker","system picker, SAF, single/multi, limits, URI grants OK");
            result.putString("names",BankNamesProbe.verify(getTargetContext()));
            result.putString("brands",BrandProbe.verify(getTargetContext()));
            verify(reader,"A","Север","Мир 1234","Супермаркеты 5|Аптеки 7.5|Такси 3");
            verify(reader,"B","Восток","Мир 4567","Супермаркеты 10|Кино 4|АЗС 6 только онлайн");
            verify(reader,"C","Север","Мир 1234","Супермаркеты 5|Аптеки 9|Кафе 2");
            result.putString("result","OCR OK, 9/9");

            LayoutProbe.verify(reader);
            result.putString("layouts","15/15, 60 строк, условия, банк, ставки и предупреждения");
            ColumnsProbe.verify(reader);
            result.putString("columns","Light and dark rates, service rows OK");
            verifyWidgets();
            result.putString("widgets","4/4");
            verifyFeedback();
            OfferEditorProbe.clickFive(this);
            result.putString("rateButton","5%: click and confirm OK");
            if (export) Previews.export(getTargetContext());
            result.putString("feedback","text/plain, GitHub draft URI, long text fallback, Telegram URI OK");
            finish(-1,result);
        } catch (Exception | AssertionError ex) {
            result.putString("failure",ex.toString());
            finish(0,result);
        }
    }
}
