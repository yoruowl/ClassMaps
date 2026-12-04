package com.example.classmaps.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.classmaps.R;

public class FloorPlanView extends View {

    public interface OnImageLongPressListener {
        void onImageLongPress(float x, float y);
    }

    private static final float MAX_ZOOM = 6f;
    private static final float DOUBLE_TAP_ZOOM = 2.5f;

    private final Matrix matrix = new Matrix();
    private final float[] matrixValues = new float[9];
    private final RectF imageRect = new RectF();
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint markerFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerStroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    @Nullable private Bitmap bitmap;
    @Nullable private float[] marker;
    @Nullable private float[] pendingFocus;
    @Nullable private OnImageLongPressListener longPressListener;
    private final Matrix inverse = new Matrix();
    private float fitScale = 1f;
    private boolean needsFit = true;

    public FloorPlanView(Context context) {
        super(context);
        init(context);
    }

    public FloorPlanView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public FloorPlanView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setContentDescription(context.getString(R.string.cd_floor_plan));
        setBackgroundColor(ContextCompat.getColor(context, R.color.floor_background));

        markerFill.setColor(ContextCompat.getColor(context, R.color.hazard));
        markerStroke.setColor(ContextCompat.getColor(context, R.color.surface));
        markerStroke.setStyle(Paint.Style.STROKE);
        markerStroke.setStrokeWidth(dp(3));

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                zoomBy(detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onScroll(@Nullable MotionEvent e1, @NonNull MotionEvent e2,
                                    float distanceX, float distanceY) {
                matrix.postTranslate(-distanceX, -distanceY);
                keepImageOnScreen();
                invalidate();
                return true;
            }

            @Override
            public void onLongPress(@NonNull MotionEvent e) {
                if (longPressListener == null || bitmap == null || !matrix.invert(inverse)) return;
                float[] p = {e.getX(), e.getY()};
                inverse.mapPoints(p);
                float x = p[0] / bitmap.getWidth();
                float y = p[1] / bitmap.getHeight();
                if (x >= 0 && x <= 1 && y >= 0 && y <= 1) longPressListener.onImageLongPress(x, y);
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (currentScale() > fitScale * 1.5f) {
                    fitToView();
                } else {
                    zoomBy(DOUBLE_TAP_ZOOM * fitScale / currentScale(), e.getX(), e.getY());
                }
                return true;
            }
        });
    }
    public void setFloorPlan(@DrawableRes int imageRes) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565; // plans are opaque; half the memory
        bitmap = BitmapFactory.decodeResource(getResources(), imageRes, options);
        marker = null;
        pendingFocus = null;
        needsFit = true;
        requestLayout();
        invalidate();
    }

    public void setMarker(float x, float y) {
        marker = new float[]{x, y};
        invalidate();
    }

    public void clearMarker() {
        marker = null;
        invalidate();
    }

    public void focusOn(float x, float y) {
        pendingFocus = new float[]{x, y};
        invalidate();
    }

    public void setOnImageLongPressListener(@Nullable OnImageLongPressListener listener) {
        longPressListener = listener;
    }
    public void resetZoom() {
        fitToView();
    }


    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        needsFit = true;
    }

    private void fitToView() {
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) return;
        float scaleX = (float) getWidth() / bitmap.getWidth();
        float scaleY = (float) getHeight() / bitmap.getHeight();
        fitScale = Math.min(scaleX, scaleY);
        matrix.setScale(fitScale, fitScale);
        keepImageOnScreen();
        needsFit = false;
        invalidate();
    }

    private void zoomBy(float factor, float focusX, float focusY) {
        float target = currentScale() * factor;
        float clamped = Math.max(fitScale, Math.min(target, fitScale * MAX_ZOOM));
        float applied = clamped / currentScale();
        matrix.postScale(applied, applied, focusX, focusY);
        keepImageOnScreen();
        invalidate();
    }

    private float currentScale() {
        matrix.getValues(matrixValues);
        return matrixValues[Matrix.MSCALE_X];
    }

    private void keepImageOnScreen() {
        if (bitmap == null) return;
        imageRect.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
        matrix.mapRect(imageRect);
        float dx = 0;
        float dy = 0;
        float w = getWidth();
        float h = getHeight();

        if (imageRect.width() <= w) {
            dx = (w - imageRect.width()) / 2f - imageRect.left;
        } else if (imageRect.left > 0) {
            dx = -imageRect.left;
        } else if (imageRect.right < w) {
            dx = w - imageRect.right;
        }

        if (imageRect.height() <= h) {
            dy = (h - imageRect.height()) / 2f - imageRect.top;
        } else if (imageRect.top > 0) {
            dy = -imageRect.top;
        } else if (imageRect.bottom < h) {
            dy = h - imageRect.bottom;
        }
        matrix.postTranslate(dx, dy);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (bitmap == null) return super.onTouchEvent(event);
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        // Don't let a parent (e.g. a pager) steal the drag while zoomed in.
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(currentScale() > fitScale * 1.01f);
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }


    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) return;
        if (needsFit) fitToView();
        if (pendingFocus != null && getWidth() > 0) applyFocus();
        canvas.drawBitmap(bitmap, matrix, bitmapPaint);

        if (marker != null) {
            float[] point = {marker[0] * bitmap.getWidth(), marker[1] * bitmap.getHeight()};
            matrix.mapPoints(point);
            float r = dp(10);
            canvas.drawCircle(point[0], point[1], r, markerFill);
            canvas.drawCircle(point[0], point[1], r, markerStroke);
        }
    }

    private void applyFocus() {
        if (bitmap == null || pendingFocus == null) return;
        float scale = fitScale * DOUBLE_TAP_ZOOM;
        float px = pendingFocus[0] * bitmap.getWidth() * scale;
        float py = pendingFocus[1] * bitmap.getHeight() * scale;
        matrix.setScale(scale, scale);
        matrix.postTranslate(getWidth() / 2f - px, getHeight() / 2f - py);
        keepImageOnScreen();
        pendingFocus = null;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
