package ru.cashback.widget;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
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

    static void delete(Activity activity, List<Offer> selected, boolean all, boolean onlyExpired, Runnable confirmed) {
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
        } else if (onlyExpired) {
            title = "Удалить все истёкшие предложения?";
            message = "Действующие, будущие и записи без даты окончания останутся.";
        } else {
            title = "Удалить выбранные предложения?";
            StringBuilder rows=new StringBuilder();
            for (Offer o:selected) {
                if (rows.length()>0) rows.append("\n\n");
                rows.append(identity(o));
                String period=Book.compactPeriod(o,LocalDate.now());
                if (!period.isEmpty()) rows.append("\n").append(period);
            }
            message=rows.toString();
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

    static void swipe(View card, Runnable askDelete) {
        ViewGroup parent = (ViewGroup) card.getParent();
        int index = parent.indexOfChild(card);
        ViewGroup.LayoutParams params = card.getLayoutParams();
        parent.removeViewAt(index);
        parent.addView(new SwipeRow(card, askDelete), index, params);
    }

    private static final class SwipeRow extends FrameLayout {
        private final View card;
        private final ImageButton delete;
        private final int actionWidth, left, right;
        private final int slop;
        private ValueAnimator settling;
        private float reveal;
        private float downX, downY, startReveal;
        private boolean open, dragging, ignoreMovement;

        SwipeRow(View card, Runnable askDelete) {
            super(card.getContext());
            this.card = card;
            left = card.getPaddingLeft();
            right = card.getPaddingRight();
            float density = getResources().getDisplayMetrics().density;
            actionWidth = Math.round(72 * density);
            slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            setClipChildren(true);

            delete = new ImageButton(getContext());
            delete.setImageResource(R.drawable.offer_trash);
            delete.setScaleType(ImageView.ScaleType.CENTER);
            delete.setContentDescription("Удалить предложение");
            GradientDrawable fill = new GradientDrawable();
            fill.setColor(0xff9e3853);
            fill.setCornerRadius(10 * density);
            delete.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44ffffff), fill, null));
            delete.setOnClickListener(v -> {
                if (!open || reveal != actionWidth) return;
                settle(false);
                askDelete.run();
            });
            setDeleteAvailable(false);
            delete.setVisibility(INVISIBLE);

            addView(delete, new LayoutParams(actionWidth, LayoutParams.MATCH_PARENT, Gravity.END));
            addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }

        private void setDeleteAvailable(boolean available) {
            delete.setClickable(available);
            delete.setFocusable(available);
            delete.setImportantForAccessibility(available
                    ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private int direction() {
            return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 : -1;
        }

        private void showReveal(float value) {
            reveal = Math.max(0, Math.min(actionWidth, value));
            int direction = direction();
            card.setTranslationX(direction * reveal);
            // Оставляем видимыми начало названия и банк, когда справа открыта корзина.
            int shift = Math.round(reveal);
            int start = direction < 0 ? left : right;
            int inset = Math.max(0, shift - start / 2);
            card.setPadding(left + (direction < 0 ? inset : 0), card.getPaddingTop(),
                    right + (direction > 0 ? inset : 0), card.getPaddingBottom());
            delete.setTranslationX(direction * (reveal - actionWidth));
            delete.setVisibility(reveal > 0 ? VISIBLE : INVISIBLE);
        }

        private void stopSettling() {
            if (settling != null) {
                settling.cancel();
                settling = null;
            }
        }

        private void settle(boolean opened) {
            stopSettling();
            open = opened;
            int target = open ? actionWidth : 0;
            setDeleteAvailable(open && reveal == target);
            if (reveal == target) return;

            settling = ValueAnimator.ofFloat(reveal, target);
            settling.setDuration(140);
            settling.addUpdateListener(animation -> {
                showReveal((float) animation.getAnimatedValue());
                if (open && reveal == target) setDeleteAvailable(true);
            });
            settling.start();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    dragging = ignoreMovement = false;
                    return false;
                case MotionEvent.ACTION_POINTER_DOWN:
                    ignoreMovement = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (ignoreMovement) return false;
                    float dx = event.getX() - downX;
                    float dy = Math.abs(event.getY() - downY);
                    if (Math.abs(dx) <= 1.5f * dy) {
                        if (dy > slop) ignoreMovement = true;
                        return false;
                    }
                    if (Math.abs(dx) <= slop) return false;
                    stopSettling();
                    dragging = true;
                    startReveal = reveal;
                    setDeleteAvailable(false);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    showReveal(startReveal + direction() * dx);
                    return true;
                default:
                    return false;
            }
        }

        // Карточка и кнопка сами обрабатывают нажатия. Здесь остаётся только перехваченный жест.
        @android.annotation.SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_POINTER_DOWN:
                    ignoreMovement = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (dragging && !ignoreMovement)
                        showReveal(startReveal + direction() * (event.getX() - downX));
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        boolean completed = event.getActionMasked() == MotionEvent.ACTION_UP && !ignoreMovement;
                        if (completed) {
                            showReveal(startReveal + direction() * (event.getX() - downX));
                            settle(reveal >= actionWidth * (open ? .4f : .6f));
                        } else settle(open);
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    dragging = false;
                    break;
                default:
                    break;
            }
            return true;
        }

        @Override protected void onDetachedFromWindow() {
            stopSettling();
            showReveal(open ? actionWidth : 0);
            setDeleteAvailable(open);
            super.onDetachedFromWindow();
        }
    }
}
