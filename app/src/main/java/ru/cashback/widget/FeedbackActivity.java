package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.content.*;
import android.os.Build;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

/** В отзыве только набранный текст. Экран не читает предложения, файлы и входящие Intent. */
public final class FeedbackActivity extends Activity {
    private static final Uri ISSUES=Uri.parse("https://github.com/axtrace/cashback-widget/issues/new");
    // Учитываем длину всей ссылки после кодирования кириллицы и специальных символов.
    private static final int MAX_LINK_LENGTH=1800;
    private EditText message;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.feedback);
        message=findViewById(R.id.message);
        findViewById(R.id.issues).setOnClickListener(v->withText(this::confirmIssue));
        findViewById(R.id.community).setOnClickListener(v->openCommunity());
        findViewById(R.id.share).setOnClickListener(v->withText(this::share));
        findViewById(R.id.copy).setOnClickListener(v->withText(this::copy));
        findViewById(R.id.back).setOnClickListener(v->finish());
    }

    static Intent communityIntent() {
        return new Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/keshaback_group"));
    }

    private void openCommunity() {
        try { startActivity(communityIntent()); }
        catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this,"Откройте @keshaback_group в Telegram",Toast.LENGTH_LONG).show();
        }
    }

    private void withText(java.util.function.Consumer<String> action) {
        String text=message.getText().toString().trim();
        if (text.isEmpty()) {
            message.setError(getString(R.string.feedback_empty));
            message.requestFocus();
        } else action.accept(text);
    }

    static Intent issueIntent(String text) {
        Uri draft=ISSUES.buildUpon().appendQueryParameter("body",text).build();
        return new Intent(Intent.ACTION_VIEW,draft.toString().length()<=MAX_LINK_LENGTH?draft:ISSUES);
    }

    private void confirmIssue(String text) {
        Intent view=issueIntent(text);
        boolean copyFirst=ISSUES.equals(view.getData());
        new AlertDialog.Builder(this).setTitle(R.string.feedback_issues)
                .setMessage(copyFirst?R.string.feedback_long:R.string.feedback_public)
                .setNegativeButton(R.string.feedback_cancel,null)
                .setPositiveButton(copyFirst?R.string.feedback_copy_open:R.string.feedback_open,(d,w)->{
                    if (copyFirst && !copy(text)) return;
                    try {
                        startActivity(view);
                    } catch (ActivityNotFoundException | SecurityException ex) {
                        String[] options={getString(R.string.feedback_copy),getString(R.string.feedback_share)};
                        new AlertDialog.Builder(this).setTitle(R.string.feedback_no_browser)
                                .setItems(options,(a,b)->{ if (b==0) copy(text); else share(text); })
                                .setNegativeButton(R.string.feedback_cancel,null).show();
                    }
                }).show();
    }

    static Intent shareIntent(String text) {
        return new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);
    }

    private void share(String text) {
        try {
            startActivity(Intent.createChooser(shareIntent(text),getString(R.string.feedback_share)));
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this,R.string.feedback_no_share,Toast.LENGTH_LONG).show();
        }
    }

    private boolean copy(String text) {
        ClipboardManager clipboard=getSystemService(ClipboardManager.class);
        try {
            if (clipboard!=null) {
                clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.feedback),text));
                if (Build.VERSION.SDK_INT<33)
                    Toast.makeText(this,R.string.feedback_copied,Toast.LENGTH_SHORT).show();
                return true;
            }
        } catch (SecurityException ignored) { /* Можно выделить текст в поле. */ }
        Toast.makeText(this,R.string.feedback_no_copy,Toast.LENGTH_LONG).show();
        return false;
    }
}
