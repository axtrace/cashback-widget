package ru.cashback.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Consumer;

/** Запись данных выполняет вызывающий экран только после явного подтверждения. */
final class OfferActions {
    private static final int PANEL=0xff192b40, TEXT=0xfff4f7fb, MUTED=0xffb9c9d9,
            ACCENT=0xff83e4c0, REMOVE=0xffffa7be;

    private OfferActions() {}

    private static CharSequence colored(String text, int color) {
        SpannableString value = new SpannableString(text);
        value.setSpan(new ForegroundColorSpan(color), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return value;
    }

    private static void show(AlertDialog dialog, boolean deleting) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            float density = dialog.getContext().getResources().getDisplayMetrics().density;
            GradientDrawable panel = new GradientDrawable();
            panel.setColor(PANEL);
            panel.setCornerRadius(20 * density);
            window.setBackgroundDrawable(new InsetDrawable(panel, Math.round(12 * density)));
        }
        dialog.show();
        for (int id : new int[]{AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_POSITIVE}) {
            Button button = dialog.getButton(id);
            if (button == null) continue;
            button.setAllCaps(false);
            button.setTextColor(id == AlertDialog.BUTTON_NEGATIVE ? MUTED :
                    deleting && id == AlertDialog.BUTTON_POSITIVE ? REMOVE : ACCENT);
        }
    }

    private static String identity(Offer o) {
        String card = Book.visible(o.card);
        String condition = Book.visible(o.condition);
        return Book.name(o) + " · " + Book.percent(o) + "\n" + o.bank
                + (card.isEmpty() ? "" : " · " + card)
                + (condition.isEmpty() ? "" : "\n" + condition);
    }

    static void extend(Activity activity, Offer old, Consumer<Offer> apply) {
        LocalDate today = LocalDate.now();
        if (OfferDates.earliestEnd(old, today).isAfter(OfferDates.LAST)) {
            Toast.makeText(activity, "Уже указан максимальный срок", Toast.LENGTH_LONG).show();
            return;
        }
        LocalDate[] chosen = {OfferDates.suggestedEnd(old, today)};
        String summary = identity(old) + (old.end.isEmpty() ? "" : "\n\nТекущий срок по " + Book.show(old.end));
        AlertDialog confirm = new AlertDialog.Builder(activity)
                .setTitle(colored(old.end.isEmpty() ? "Указать срок" : "Продлить срок", TEXT))
                .setMessage(colored(summary, TEXT))
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Дата", null)
                .setPositiveButton(old.end.isEmpty() ? "Сохранить" : "Продлить", null)
                .create();
        Runnable preview = () -> confirm.setMessage(colored(summary + "\n\nНовый срок по "
                + Book.DATE.format(chosen[0]) + " включительно", TEXT));
        preview.run();
        show(confirm, false);
        confirm.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            LocalDate minimum = OfferDates.earliestEnd(old, LocalDate.now());
            LocalDate date = chosen[0].isBefore(minimum) ? minimum : chosen[0];
            DatePickerDialog picker = new DatePickerDialog(activity, (view, year, month, day) -> {
                chosen[0] = LocalDate.of(year, month + 1, day);
                preview.run();
            }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            ZoneId zone = ZoneId.systemDefault();
            if (date.getYear() >= 2100)
                picker.getDatePicker().setMaxDate(OfferDates.LAST.atStartOfDay(zone).toInstant().toEpochMilli());
            picker.getDatePicker().setMinDate(minimum.atStartOfDay(zone).toInstant().toEpochMilli());
            picker.getDatePicker().updateDate(date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            show(picker, false);
            picker.getButton(AlertDialog.BUTTON_NEGATIVE).setText("Отмена");
            picker.getButton(AlertDialog.BUTTON_POSITIVE).setText("Выбрать");
        });
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Offer updated;
            try { updated = OfferDates.extended(old, chosen[0], LocalDate.now()); }
            catch (IllegalArgumentException ex) {
                Toast.makeText(activity, ex.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            confirm.dismiss();
            apply.accept(updated);
        });
    }

    static void delete(Activity activity, List<Offer> selected, boolean all, Runnable confirmed) {
        int count = selected.size();
        if (count == 0) return;
        String title, message;
        if (all) {
            title = "Удалить все предложения?";
            message = "Будут удалены все записи, включая будущие и действующие.";
        } else if (count == 1) {
            Offer o = selected.get(0);
            title = OfferDates.expired(o, LocalDate.now()) ? "Удалить истёкшее предложение?" : "Удалить предложение?";
            message = identity(o) + (o.end.isEmpty() ? "" : "\nПо " + Book.show(o.end));
        } else {
            title = "Удалить все истёкшие предложения?";
            message = "Действующие, будущие и записи без даты окончания останутся.";
        }
        message += "\n\nПредложений к удалению — " + count + ". Отменить удаление будет нельзя.";
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(colored(title, TEXT))
                .setMessage(colored(message, TEXT))
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, which) -> confirmed.run())
                .create();
        show(dialog, true);
    }

    /** Обычное нажатие обрабатывает сама строка, вертикальный жест остаётся у ScrollView. */
    static void swipe(View view, Runnable askDelete) {
        int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        float minimum = 64 * view.getResources().getDisplayMetrics().density;
        view.setOnTouchListener(new View.OnTouchListener() {
            private float x, y;
            private boolean dragging, ignored;

            private void cancelTap(View v, MotionEvent e) {
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                v.onTouchEvent(cancel);
                cancel.recycle();
            }

            // На тапе возвращаем false. View.onTouchEvent сам вызовет performClick ровно один раз.
            @android.annotation.SuppressLint("ClickableViewAccessibility")
            @Override public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    x = event.getX();
                    y = event.getY();
                    dragging = ignored = false;
                    return false;
                }
                if (action == MotionEvent.ACTION_CANCEL) {
                    dragging = false;
                    return false;
                }
                if (action == MotionEvent.ACTION_POINTER_DOWN) {
                    ignored = true;
                    cancelTap(v, event);
                }
                if (ignored) return true;
                float dx = Math.abs(event.getX() - x), dy = Math.abs(event.getY() - y);
                if (!dragging && Math.max(dx, dy) > slop) {
                    cancelTap(v, event);
                    if (dx <= 2 * dy) {
                        ignored = true;
                        return true;
                    }
                    dragging = true;
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (!dragging) return false;
                if (action == MotionEvent.ACTION_UP) {
                    dragging = false;
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                    if (dx > dy * 2 && dx >= Math.max(minimum, v.getWidth() * .25f))
                        askDelete.run();
                }
                return true;
            }
        });
    }
}
