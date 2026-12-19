package ru.cashback.widget;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class PickerProbe {
    static void verify(Context context) {
        for (String action : new String[]{Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT}) {
            Intent picker = ScreenshotPicker.localPicker(action);
            if (!action.equals(picker.getAction()) || !"image/*".equals(picker.getType())
                    || !picker.hasCategory(Intent.CATEGORY_OPENABLE)
                    || !picker.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
                    || !picker.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
                throw new AssertionError("Настройки системного выбора файлов");
        }
        Intent photo = ScreenshotPicker.photoPicker();
        if (photo != null && (!MediaStore.ACTION_PICK_IMAGES.equals(photo.getAction())
                || !"image/*".equals(photo.getType()) || photo.getIntExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 0) < 2
                || photo.getIntExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 0) > ScreenshotPicker.LIMIT))
            throw new AssertionError("Настройки фотопикера Android");

        Uri first = image(1), second = image(2), third = image(3);
        ClipData clip = ClipData.newRawUri("1", first);
        clip.addItem(new ClipData.Item(second));
        expect(ScreenshotPicker.selection(new Intent().setData(first), false),
                Collections.singletonList(first), false, false);
        Intent pickResult = new Intent().setData(first);
        pickResult.setClipData(clip);
        expect(ScreenshotPicker.selection(pickResult, false),
                Arrays.asList(first, second), false, false);
        Intent single = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, third);
        if (!ScreenshotPicker.isShare(single)) throw new AssertionError("Одиночный снимок из галереи");
        expect(ScreenshotPicker.selection(single, true), Collections.singletonList(third), false, false);
        Intent multiple = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*");
        multiple.setClipData(clip);
        if (!ScreenshotPicker.isShare(multiple)) throw new AssertionError("Несколько снимков из галереи");
        expect(ScreenshotPicker.selection(multiple, true), Arrays.asList(first, second), false, false);
        multiple.putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(Arrays.asList(second, third)));
        expect(ScreenshotPicker.selection(multiple, true), Arrays.asList(first, second, third), false, false);
        multiple.setType("text/plain");
        expect(ScreenshotPicker.selection(multiple, true), Collections.emptyList(), false, false);

        clip.addItem(new ClipData.Item(Uri.parse("file:///storage/1.png")));
        clip.addItem(new ClipData.Item(Uri.parse("https://example.invalid/1.png")));
        clip.addItem(new ClipData.Item(Uri.parse("content:///1.png")));
        clip.addItem(new ClipData.Item("Обычный текст"));
        expect(ScreenshotPicker.selection(pickResult, false),
                Arrays.asList(first, second), false, true);
        expect(ScreenshotPicker.selection(new Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, "обычный текст"), true), Collections.emptyList(), false, true);
        if (ScreenshotPicker.canRead(context, first) || ScreenshotPicker.canRead(context, Uri.parse("content://"
                + context.getPackageName() + ".updates/file.apk")))
            throw new AssertionError("Открыт URI без временного разрешения");

        ClipData batch = ClipData.newRawUri("1", first);
        List<Uri> full = new ArrayList<>();
        full.add(first);
        for (int i = 2; i <= ScreenshotPicker.LIMIT; i++) {
            batch.addItem(new ClipData.Item(image(i)));
            full.add(image(i));
        }
        batch.addItem(new ClipData.Item(first));
        Intent result = new Intent();
        result.setClipData(batch);
        expect(ScreenshotPicker.selection(result, false), full, false, false);
        batch.addItem(new ClipData.Item(image(ScreenshotPicker.LIMIT + 1)));
        expect(ScreenshotPicker.selection(result, false), full, true, false);
        expect(ScreenshotPicker.selection(null, false), Collections.emptyList(), false, false);
    }

    private static Uri image(int n) { return Uri.parse("content://ru.cashback.probe.images/" + n); }

    private static void expect(ScreenshotPicker.Selection selection, List<Uri> images, boolean tooMany,
                               boolean invalid) {
        if (!selection.images().equals(images) || selection.tooMany != tooMany || selection.invalid != invalid)
            throw new AssertionError("Неверно выбранные снимки, порядок, повторы или ограничение размера пакета");
    }
}
