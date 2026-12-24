package exchangerates.complexprogrammer.uz.services;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import java.io.InputStream;

import exchangerates.complexprogrammer.uz.R;

/** Flags bundled in assets/flags as small 3:2 WebP files, so they need no network. */
public class Flags {
    private static final LruCache<String, Bitmap> memory = new LruCache<>(90);

    public static void load(ImageView target, String ccy) {
        Bitmap flag = get(target.getContext(), ccy);
        if (flag != null) target.setImageBitmap(flag);
        else target.setImageResource(R.drawable.ic_flag_placeholder);
    }

    /** Null when the currency has no bundled flag. */
    @Nullable
    public static Bitmap get(Context context, String ccy) {
        Bitmap cached = memory.get(ccy);
        if (cached != null) return cached;
        try (InputStream in = context.getAssets().open("flags/" + ccy + ".webp")) {
            Bitmap flag = BitmapFactory.decodeStream(in);
            if (flag != null) memory.put(ccy, flag);
            return flag;
        } catch (Exception e) {
            return null;
        }
    }

    /** With rounded corners baked in, for the widget, where views cannot clip. */
    @Nullable
    public static Bitmap rounded(Context context, String ccy) {
        Bitmap flag = get(context, ccy);
        if (flag == null) return null;
        Bitmap out = Bitmap.createBitmap(flag.getWidth(), flag.getHeight(), Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(flag, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float radius = flag.getHeight() / 5f;
        new Canvas(out).drawRoundRect(0, 0, flag.getWidth(), flag.getHeight(), radius, radius, paint);
        return out;
    }
}
