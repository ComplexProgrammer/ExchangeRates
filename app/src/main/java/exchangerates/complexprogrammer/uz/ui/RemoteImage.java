package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.services.ApiClient;
import okhttp3.Request;
import okhttp3.Response;

/** Pictures of messages and the profile photo. The HTTP cache keeps the files, a small one the decoded pictures. */
public class RemoteImage {
    private static final int MAX_PX = 1024;
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final ExecutorService executor = Executors.newFixedThreadPool(2);
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(12 * 1024) {
        @Override
        protected int sizeOf(String url, Bitmap bitmap) {
            return bitmap.getByteCount() / 1024;
        }
    };

    /** The view stays gone until the picture is there, and for good if there is none. */
    public static void load(ImageView view, @Nullable String url) {
        view.setTag(R.id.remote_image, url);
        Bitmap ready = url == null ? null : cache.get(url);
        show(view, ready);
        if (ready != null || url == null || url.isEmpty()) return;
        Context context = view.getContext().getApplicationContext();
        executor.execute(() -> {
            Bitmap bitmap = download(context, url);
            if (bitmap == null) return;
            cache.put(url, bitmap);
            main.post(() -> {
                // The row may show another message by now.
                if (url.equals(view.getTag(R.id.remote_image))) show(view, bitmap);
            });
        });
    }

    private static void show(ImageView view, @Nullable Bitmap bitmap) {
        view.setImageBitmap(bitmap);
        view.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
    }

    /** Null if there is no picture; the message is still useful without it. */
    @WorkerThread
    @Nullable
    public static Bitmap download(Context context, @Nullable String url) {
        if (url == null || !url.startsWith("https://")) return null;
        try (Response response = ApiClient.getHttpClient(context)
                .newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body().contentLength() > MAX_BYTES) return null;
            byte[] bytes = response.body().bytes();
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            int sample = 1;
            while (Math.max(options.outWidth, options.outHeight) / sample > MAX_PX) sample *= 2;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (IOException | IllegalArgumentException | OutOfMemoryError e) {
            return null;
        }
    }
}
