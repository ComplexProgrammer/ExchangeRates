package exchangerates.complexprogrammer.uz.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.List;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.models.HistoryPoint;
import exchangerates.complexprogrammer.uz.services.Formatters;

/** Rate history line with first/last dates and a touch tooltip, or a bare sparkline for the main screen. */
public class LineChartView extends View {
    private static final int DRAW_MS = 600;

    private final List<HistoryPoint> points = new ArrayList<>();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private final RectF plot = new RectF();
    private final RectF tooltipRect = new RectF();
    private final boolean sparkline;
    private final int lineColor;
    private final int touchSlop;
    private ValueAnimator animator;
    private float progress = 1;
    private float downX;
    private int selected = -1;
    private double min, range;

    public LineChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.LineChartView);
        sparkline = array.getBoolean(R.styleable.LineChartView_sparkline, false);
        array.recycle();
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        lineColor = ContextCompat.getColor(context, sparkline ? R.color.hero_line : R.color.brand);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(sparkline ? 2.5f : 3));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(lineColor);

        gridPaint.setColor(ContextCompat.getColor(context, R.color.divider));
        gridPaint.setStrokeWidth(dp(1));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        labelPaint.setTextSize(sp(12));
        labelPaint.setTypeface(ResourcesCompat.getFont(context, R.font.inter_regular));

        markerPaint.setColor(lineColor);

        tooltipPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        tooltipTextPaint.setColor(ContextCompat.getColor(context, R.color.surface));
        tooltipTextPaint.setTextSize(sp(13));
        tooltipTextPaint.setTypeface(ResourcesCompat.getFont(context, R.font.inter_semibold));
    }

    public void setPoints(@Nullable List<HistoryPoint> data) {
        points.clear();
        if (data != null) points.addAll(data);
        selected = -1;
        min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (HistoryPoint p : points) {
            min = Math.min(min, p.rate);
            max = Math.max(max, p.rate);
        }
        range = max - min;
        if (range == 0) range = Math.max(1, max * 0.01);
        updateDescription();

        if (animator != null) animator.cancel();
        if (points.size() >= 2) {
            animator = ValueAnimator.ofFloat(0, 1).setDuration(DRAW_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.end();
        super.onDetachedFromWindow();
    }

    private void updateDescription() {
        if (points.size() < 2) {
            setContentDescription(null);
            return;
        }
        HistoryPoint first = points.get(0);
        HistoryPoint last = points.get(points.size() - 1);
        Context c = getContext();
        setContentDescription(Formatters.fullDate(c, first.time) + ": " + Formatters.money(c, first.rate) + " → "
                + Formatters.fullDate(c, last.time) + ": " + Formatters.money(c, last.rate));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (points.size() < 2) return;

        // Room for the round line ends and the end marker.
        float edge = dp(6);
        float labels = sparkline ? 0 : labelPaint.getTextSize() + dp(10);
        plot.set(getPaddingLeft() + edge, getPaddingTop() + edge,
                getWidth() - getPaddingRight() - edge, getHeight() - getPaddingBottom() - edge - labels);
        if (plot.width() <= 0 || plot.height() <= 0) return;

        Context c = getContext();
        if (!sparkline) {
            for (int i = 0; i <= 2; i++) {
                float y = plot.top + plot.height() * i / 2;
                canvas.drawLine(plot.left, y, plot.right, y, gridPaint);
            }
            String firstDate = Formatters.shortDate(c, points.get(0).time);
            String lastDate = Formatters.shortDate(c, points.get(points.size() - 1).time);
            float baseline = getHeight() - getPaddingBottom() - labelPaint.descent();
            canvas.drawText(firstDate, plot.left, baseline, labelPaint);
            canvas.drawText(lastDate, plot.right - labelPaint.measureText(lastDate), baseline, labelPaint);
        }

        buildPaths();
        canvas.save();
        canvas.clipRect(0, 0, plot.left + plot.width() * progress + (progress == 1 ? edge : 0), getHeight());
        fillPaint.setShader(new LinearGradient(0, plot.top, 0, plot.bottom,
                ColorUtils.setAlphaComponent(lineColor, 80), ColorUtils.setAlphaComponent(lineColor, 0),
                Shader.TileMode.CLAMP));
        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);
        canvas.restore();

        if (selected >= 0 && selected < points.size()) {
            drawTooltip(canvas, c);
        } else if (progress == 1) {
            int last = points.size() - 1;
            drawMarker(canvas, xFor(last), yFor(points.get(last).rate));
        }
    }

    /** Horizontal control points keep the curve smooth without overshooting real rates. */
    private void buildPaths() {
        linePath.reset();
        float previousX = xFor(0), previousY = yFor(points.get(0).rate);
        linePath.moveTo(previousX, previousY);
        for (int i = 1; i < points.size(); i++) {
            float x = xFor(i), y = yFor(points.get(i).rate);
            float middle = (previousX + x) / 2;
            linePath.cubicTo(middle, previousY, middle, y, x, y);
            previousX = x;
            previousY = y;
        }
        fillPath.set(linePath);
        fillPath.lineTo(plot.right, plot.bottom);
        fillPath.lineTo(plot.left, plot.bottom);
        fillPath.close();
    }

    private void drawMarker(Canvas canvas, float x, float y) {
        markerPaint.setColor(ColorUtils.setAlphaComponent(lineColor, 70));
        canvas.drawCircle(x, y, dp(6), markerPaint);
        markerPaint.setColor(lineColor);
        canvas.drawCircle(x, y, dp(3.5f), markerPaint);
    }

    private void drawTooltip(Canvas canvas, Context c) {
        HistoryPoint p = points.get(selected);
        float x = xFor(selected);
        float y = yFor(p.rate);
        canvas.drawLine(x, plot.top, x, plot.bottom, gridPaint);
        drawMarker(canvas, x, y);

        String text = Formatters.fullDate(c, p.time) + "   " + Formatters.money(c, p.rate);
        float padding = dp(10);
        float width = tooltipTextPaint.measureText(text) + padding * 2;
        float height = tooltipTextPaint.getTextSize() + padding * 2;
        float left = Math.max(plot.left, Math.min(x - width / 2, plot.right - width));
        // Above the point, or below it when there is no room, so it never covers the point itself.
        float top = y - height - dp(12);
        if (top < 0) top = y + dp(12);
        tooltipRect.set(left, top, left + width, top + height);
        canvas.drawRoundRect(tooltipRect, dp(12), dp(12), tooltipPaint);
        canvas.drawText(text, left + padding,
                tooltipRect.centerY() - (tooltipTextPaint.ascent() + tooltipTextPaint.descent()) / 2, tooltipTextPaint);
    }

    private float xFor(int index) {
        return plot.left + plot.width() * index / (points.size() - 1);
    }

    private float yFor(double rate) {
        return (float) (plot.bottom - (rate - min) / range * plot.height());
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (sparkline || points.size() < 2) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                select(event.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                // Only a sideways drag belongs to the chart; a vertical one keeps scrolling the page.
                if (Math.abs(event.getX() - downX) > touchSlop) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                select(event.getX());
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                selected = -1;
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void select(float x) {
        float fraction = (x - plot.left) / Math.max(1, plot.width());
        selected = Math.round(Math.max(0, Math.min(1, fraction)) * (points.size() - 1));
        invalidate();
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
    }
}
