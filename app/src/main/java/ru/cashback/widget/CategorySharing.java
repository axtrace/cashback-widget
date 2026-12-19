package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Подготавливает одно выбранное название к ручной публикации. */
final class CategorySharing {
    private static final String PREFERENCES="category_sharing";
    private static final String ENABLED="enabled";
    private static final Uri ISSUES=Uri.parse("https://github.com/axtrace/cashback-widget/issues/new");
    private static final int BACKGROUND=0xff101b2b, PANEL=0xff192b40, TEXT=0xfff4f7fb,
            MUTED=0xffb9c9d9, ACCENT=0xff83e4c0;

    private CategorySharing() {}

    static void show(Activity activity) {
        LinearLayout body=column(activity);
        text(body,"Участие в словаре",21,TEXT,true);
        text(body,"Введите новое название категории вручную. Для участия Кеша хранит на устройстве только состояние переключателя.",15,MUTED,false);
        Switch consent=new Switch(activity);
        consent.setText("Разрешить предлагать названия");
        consent.setTextColor(TEXT);
        consent.setTextSize(15);
        consent.setMinHeight(dp(activity,48));
        consent.setThumbTintList(stateColors(android.R.attr.state_checked,ACCENT,MUTED));
        consent.setTrackTintList(stateColors(android.R.attr.state_checked,0xff427969,0xff48617d));
        consent.setChecked(participationEnabled(activity));
        body.addView(consent,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        text(body,"Разрешение можно отозвать здесь в любой момент.",14,MUTED,false);

        Button choose=action(body,"Ввести название");
        choose.setEnabled(consent.isChecked());
        choose.setOnClickListener(v->choose(activity));
        consent.setOnCheckedChangeListener((view,checked)->{
            setParticipationEnabled(activity,checked);
            choose.setEnabled(checked);
        });
        display(builder(activity).setView(scroll(body)).setNegativeButton("Закрыть",null));
    }

    private static void choose(Activity activity) {
        if (!participationEnabled(activity)) return;
        LinearLayout body=column(activity);
        TextView heading=text(body,"Новое название категории",21,TEXT,true);
        heading.setLabelFor(android.R.id.input);
        text(body,"Введите от 3 до 48 знаков. Подойдут буквы, одиночные пробелы и дефисы.",15,MUTED,false);
        EditText input=new EditText(activity);
        input.setId(android.R.id.input);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(input.getImeOptions()|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        input.setHint("Название категории");
        body.addView(input,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog=display(builder(activity).setView(scroll(body)).setNegativeButton("Отмена",null)
                .setPositiveButton("Предпросмотр",null));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if (!participationEnabled(activity)) { dialog.dismiss(); return; }
            String name=input.getText().toString();
            String error=CategoryDictionary.proposalError(name);
            if (!error.isEmpty()) { input.setError(error); return; }
            dialog.dismiss();
            preview(activity,name);
        });
    }

    private static void preview(Activity activity,String name) {
        if (!participationEnabled(activity) || !CategoryDictionary.isApprovedProposal(name)) return;
        LinearLayout body=column(activity);
        text(body,"Предпросмотр",21,TEXT,true);
        TextView value=text(body,name,18,TEXT,true);
        value.setBackground(rounded(activity,PANEL,12));
        value.setPadding(dp(activity,12),dp(activity,10),dp(activity,12),dp(activity,10));
        text(body,"На GitHub откроется пустая форма. Вставьте название и отправьте его сами. После публикации текст и имя вашего аккаунта будут видны всем.",15,MUTED,false);

        CheckBox confirmed=new CheckBox(activity);
        confirmed.setText("В названии нет личных данных, банков и реквизитов");
        confirmed.setTextSize(15);
        confirmed.setTextColor(TEXT);
        confirmed.setButtonTintList(stateColors(android.R.attr.state_checked,ACCENT,MUTED));
        confirmed.setMinHeight(dp(activity,48));
        body.addView(confirmed,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        Button copy=action(body,"Скопировать название");
        Button open=action(body,"Открыть пустую форму GitHub");
        copy.setEnabled(false);
        open.setEnabled(false);
        confirmed.setOnCheckedChangeListener((view,checked)->{
            copy.setEnabled(checked);
            open.setEnabled(checked);
        });
        copy.setOnClickListener(v->{ if (confirmed.isChecked()) copy(activity,name); });
        open.setOnClickListener(v->{ if (confirmed.isChecked()) open(activity,name); });
        display(builder(activity).setView(scroll(body)).setNegativeButton("Закрыть",null));
    }

    private static void open(Activity activity,String name) {
        Intent draft=draftIntent(activity,name);
        if (draft==null) return;
        try { activity.startActivity(draft); }
        catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(activity,"Не удалось открыть GitHub. Проверьте, что установлен браузер.",Toast.LENGTH_LONG).show();
        }
    }

    /** Повторная проверка при последнем действии. Метод можно проверить без запуска браузера. */
    static Intent draftIntent(Context context,String name) {
        if (!participationEnabled(context) || !CategoryDictionary.isApprovedProposal(name)) return null;
        return new Intent(Intent.ACTION_VIEW,ISSUES).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    static ClipData draftClip(Context context,String name) {
        if (!participationEnabled(context) || !CategoryDictionary.isApprovedProposal(name)) return null;
        return ClipData.newPlainText("Название категории",name);
    }

    private static void copy(Activity activity,String name) {
        ClipData clip=draftClip(activity,name);
        if (clip==null) return;
        ClipboardManager clipboard=activity.getSystemService(ClipboardManager.class);
        if (clipboard!=null) {
            try {
                clipboard.setPrimaryClip(clip);
                Toast.makeText(activity,"Название скопировано",Toast.LENGTH_SHORT).show();
                return;
            } catch (SecurityException ignored) { /* Системный буфер может быть недоступен. */ }
        }
        Toast.makeText(activity,"Не удалось скопировать название. Его можно ввести в форме вручную.",Toast.LENGTH_LONG).show();
    }

    static boolean participationEnabled(Context context) {
        return context.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).getBoolean(ENABLED,false);
    }

    static void setParticipationEnabled(Context context,boolean enabled) {
        context.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).edit().putBoolean(ENABLED,enabled).apply();
    }

    private static AlertDialog.Builder builder(Activity activity) {
        return new AlertDialog.Builder(activity,android.R.style.Theme_Material_Dialog_Alert);
    }

    private static AlertDialog display(AlertDialog.Builder builder) {
        AlertDialog dialog=builder.create();
        Window window=dialog.getWindow();
        if (window!=null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            window.setBackgroundDrawable(rounded(dialog.getContext(),BACKGROUND,18));
        }
        dialog.show();
        Button positive=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (positive!=null) positive.setTextColor(ACCENT);
        Button negative=dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (negative!=null) negative.setTextColor(ACCENT);
        return dialog;
    }

    private static LinearLayout column(Context context) {
        LinearLayout body=new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(context,22),dp(context,18),dp(context,22),dp(context,8));
        return body;
    }

    private static ScrollView scroll(LinearLayout body) {
        ScrollView scroll=new ScrollView(body.getContext());
        scroll.addView(body);
        return scroll;
    }

    private static TextView text(LinearLayout body,String value,int size,int color,boolean bold) {
        TextView label=new TextView(body.getContext());
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0,dp(body.getContext(),5),0,dp(body.getContext(),5));
        body.addView(label);
        return label;
    }

    private static Button action(LinearLayout body,String title) {
        Context context=body.getContext();
        Button button=new Button(context);
        button.setText(title);
        button.setAllCaps(false);
        button.setMinHeight(dp(context,48));
        button.setTextColor(stateColors(android.R.attr.state_enabled,ACCENT,MUTED));
        button.setBackgroundTintList(stateColors(android.R.attr.state_enabled,PANEL,BACKGROUND));
        body.addView(button,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }

    private static ColorStateList stateColors(int state,int active,int inactive) {
        return new ColorStateList(new int[][]{{state},{}},new int[]{active,inactive});
    }

    private static GradientDrawable rounded(Context context,int color,int radius) {
        GradientDrawable background=new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(context,radius));
        return background;
    }

    private static int dp(Context context,int size) {
        return Math.round(size*context.getResources().getDisplayMetrics().density);
    }
}
