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
    private boolean export;
    @Override public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        export=bundle!=null && "true".equals(bundle.getString("previews"));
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
        if (CashWidget.capacity(110)!=0 || CashWidget.capacity(146)!=1 || CashWidget.capacity(292)!=4)
            throw new AssertionError("Число вкладок для узких и широких размеров");
    }

    private static void verifyIcons() throws Exception {
        String row="{\"name\":\"Север\",\"aliases\":[\"Банк Север\"],\"color\":\"#FFFF00\",\"initials\":\"св\"}";
        String source="["+row+"]";
        IconPack pack=IconPack.read(new java.io.ByteArrayInputStream(source.getBytes("UTF-8")));
        IconPack.Badge item=pack.find("север");
        if(pack.size()!=1 || item==null || item!=pack.find(" БАНК  Север ") || pack.find("Юг")!=null
                || !item.initials.equals("СВ") || item.color!=0xffffff00 || item.ink!=android.graphics.Color.BLACK
                || new IconPack().find("Север")!=null) throw new AssertionError("Цвет, инициалы, синонимы или сброс");
        for (String invalid:new String[]{"[]","{}",source+"x","[null]",source.replace("FFFF00","red"),
                source.replace("св","1234"),source.replace("св","%%"),source.replace("Банк Север","СЕВЕР"),
                source.replace("aliases","unknown"),source.replace("Север\",\"aliases","Север\",\"name\":\"Два\",\"aliases"),
                "["+row+","+row+"]",source.replace("\"св\"","1"),"["+String.join(",",Collections.nCopies(101,row))+"]"}) {
            try { IconPack.parse(invalid); throw new AssertionError("Неверный формат значков принят"); }
            catch (IllegalArgumentException | java.io.IOException expected) {}
        }
        try {
            IconPack.read(new java.io.ByteArrayInputStream(new byte[IconPack.LIMIT+1]));
            throw new AssertionError("Принят слишком большой файл");
        } catch (IllegalArgumentException expected) {}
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
                !=PackageManager.PERMISSION_DENIED) throw new AssertionError("Запрошен доступ в интернет");
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try (Reader reader=new Reader(getTargetContext())) {
            verify(reader,"A","Север","Мир 1234","Супермаркеты 5|Аптеки 7.5|Такси 3");
            verify(reader,"B","Восток","Мир 4567","Супермаркеты 10|Кино 4|АЗС 6 только онлайн");
            verify(reader,"C","Север","Мир 1234","Супермаркеты 5|Аптеки 9|Кафе 2");
            result.putString("result","OCR OK, 9/9");
            verifyWidgets();
            result.putString("widgets","4/4");
            verifyIcons();
            result.putString("bankIcons","valid, aliases, reset, invalid, size limit OK");
            verifyFeedback();
            if (export) Previews.export(getTargetContext());
            result.putString("feedback","text/plain, GitHub draft URI, long text fallback, Telegram URI OK");
            finish(-1,result);
        } catch (Exception | AssertionError ex) {
            result.putString("failure",ex.toString());
            finish(0,result);
        }
    }
}
