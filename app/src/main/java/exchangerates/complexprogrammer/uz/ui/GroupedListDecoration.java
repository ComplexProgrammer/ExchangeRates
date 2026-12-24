package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import exchangerates.complexprogrammer.uz.R;

/** Draws the settings rows of one category as a rounded group, in the same style as the rates list. */
public class GroupedListDecoration extends RecyclerView.ItemDecoration {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    public GroupedListDecoration(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        paint.setColor(ContextCompat.getColor(context, R.color.surface));
    }

    @Override
    public void getItemOffsets(@NonNull Rect out, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        if (isRow(view)) out.bottom = Math.round(3 * density);
    }

    @Override
    public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        int total = state.getItemCount();
        for (int i = 0; i < parent.getChildCount(); i++) {
            View row = parent.getChildAt(i);
            if (!isRow(row)) continue;
            int position = parent.getChildAdapterPosition(row);
            // A row at the edge of the screen has an unseen neighbor; its corner is off screen anyway.
            boolean first = i > 0 ? !isRow(parent.getChildAt(i - 1)) : position == 0;
            boolean last = i < parent.getChildCount() - 1 ? !isRow(parent.getChildAt(i + 1)) : position == total - 1;
            float top = (first ? 24 : 8) * density;
            float bottom = (last ? 24 : 8) * density;
            path.reset();
            path.addRoundRect(row.getLeft(), row.getTop() + row.getTranslationY(), row.getRight(),
                    row.getBottom() + row.getTranslationY(),
                    new float[]{top, top, top, top, bottom, bottom, bottom, bottom}, Path.Direction.CW);
            canvas.drawPath(path, paint);
        }
    }

    /** Category titles are plain text views (pref_category.xml); everything else is a row. */
    private static boolean isRow(View view) {
        return !(view instanceof TextView);
    }
}
