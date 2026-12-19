package ru.cashback.widget;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.os.ext.SdkExtensions;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ScreenshotPicker {
    static final int LIMIT = 24;
    private static final String IMAGES = "image/*";

    static Intent photoPicker() {
        try {
            if (Build.VERSION.SDK_INT < 33 && (Build.VERSION.SDK_INT < 30
                    || SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) < 2)) return null;
            int max = Math.min(LIMIT, MediaStore.getPickImagesMaxLimit());
            if (max < 2) return null;
            return new Intent(MediaStore.ACTION_PICK_IMAGES).setType(IMAGES)
                    .putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, max);
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    static Intent localPicker(String action) {
        return new Intent(action).setType(IMAGES).addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true).putExtra(Intent.EXTRA_LOCAL_ONLY, true);
    }

    static boolean isShare(Intent intent) {
        return intent != null && (Intent.ACTION_SEND.equals(intent.getAction())
                || Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction()));
    }

    static Selection selection(Intent data, boolean shared) {
        Selection result = new Selection();
        if (data == null) return result;
        if (shared && (data.getType() == null || !data.getType().startsWith("image/"))) return result;
        try {
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount() && !result.tooMany; i++) {
                    ClipData.Item item = clip.getItemAt(i);
                    result.add(item == null ? null : item.getUri());
                }
            }
        } catch (RuntimeException malformedClip) {
            result.invalid = true;
        }
        if (shared && !result.tooMany) {
            try {
                // Older galleries can supply only EXTRA_STREAM, sometimes together with ClipData.
                Bundle extras = data.getExtras();
                Object streams = extras == null ? null : extras.get(Intent.EXTRA_STREAM);
                if (streams instanceof ArrayList<?>) {
                    for (Object stream : (ArrayList<?>) streams) {
                        if (result.tooMany) break;
                        result.add(stream);
                    }
                } else if (streams != null) result.add(streams);
            } catch (RuntimeException malformedExtras) {
                result.invalid = true;
            }
        } else if (!shared && data.getData() != null) result.add(data.getData());
        return result;
    }

    static boolean canRead(Context context, Uri uri) {
        if (!isContentUri(uri)) return false;
        String authority = uri.getAuthority();
        String provider = authority.substring(authority.lastIndexOf('@') + 1);
        String app = context.getPackageName();
        if (provider.equals(app) || provider.startsWith(app + ".")) return false;
        return context.checkUriPermission(uri, Process.myPid(), Process.myUid(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean isContentUri(Uri uri) {
        return uri != null && ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) && uri.isHierarchical()
                && uri.getAuthority() != null && !uri.getAuthority().isEmpty() && uri.toString().length() <= 4096;
    }

    static final class Selection {
        private final Set<Uri> uris = new LinkedHashSet<>();
        boolean tooMany;
        boolean invalid;

        private void add(Object value) {
            if (!(value instanceof Uri) || !isContentUri((Uri) value)) invalid = true;
            else if (!uris.contains(value)) {
                if (uris.size() == LIMIT) tooMany = true;
                else uris.add((Uri) value);
            }
        }

        List<Uri> images() { return new ArrayList<>(uris); }
    }
}
