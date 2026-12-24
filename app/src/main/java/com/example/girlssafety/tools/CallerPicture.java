package com.example.girlssafety.tools;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Keeps a small copy of the chosen picture inside the app, without the place or time stored in the original. */
final class CallerPicture {
    private static final int MAX_SIDE = 1280;

    private CallerPicture() {
    }

    /** Slow: call from a background thread. An earlier picture stays when this fails. */
    static boolean save(Context context, Uri source, File target) {
        File draft = new File(target.getPath() + ".new");
        try {
            Bitmap picture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? decode(context, source)
                    : decodeOld(context, source);
            if (picture == null) return false;
            try (FileOutputStream out = new FileOutputStream(draft)) {
                if (!picture.compress(Bitmap.CompressFormat.JPEG, 88, out)) return false;
            }
            return draft.renameTo(target);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return false;
        } finally {
            draft.delete();
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private static Bitmap decode(Context context, Uri source) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), source),
                (decoder, info, src) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setTargetSampleSize(sample(info.getSize().getWidth(), info.getSize().getHeight()));
                });
    }

    /** Android 8 only. It does not turn pictures that were taken sideways. */
    private static Bitmap decodeOld(Context context, Uri source) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            BitmapFactory.decodeStream(in, null, options);
        }
        options.inSampleSize = sample(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            return BitmapFactory.decodeStream(in, null, options);
        }
    }

    static int sample(int width, int height) {
        int sample = 1;
        while (Math.max(width, height) / sample > MAX_SIDE) sample *= 2;
        return sample;
    }
}
