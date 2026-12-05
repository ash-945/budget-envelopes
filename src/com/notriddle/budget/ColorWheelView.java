package com.notriddle.budget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** A hue and saturation wheel with an independently adjustable brightness. */
public class ColorWheelView extends View {
    private static final int[] HUES = {
        Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final float[] hsv = {0, 0, 1};
    private Shader hueGradient;
    private Shader saturationGradient;
    private float centerX;
    private float centerY;
    private float radius;
    private Runnable onColorChanged;

    public ColorWheelView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    void setOnColorChanged(Runnable listener) {
        onColorChanged = listener;
    }

    void setColor(int color) {
        Color.colorToHSV(color, hsv);
        invalidate();
    }

    void setHsv(float[] values) {
        System.arraycopy(values, 0, hsv, 0, hsv.length);
        invalidate();
    }

    float[] getHsv() {
        return hsv.clone();
    }

    int getColor() {
        return Color.HSVToColor(hsv);
    }

    float getBrightness() {
        return hsv[2];
    }

    void setBrightness(float value) {
        hsv[2] = value;
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int diameter = Math.round(252 * density);
        int width = resolveSize(diameter, widthSpec);
        setMeasuredDimension(width, resolveSize(Math.min(diameter, width), heightSpec));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        centerX = width / 2f;
        centerY = height / 2f;
        radius = Math.max(0, Math.min(centerX, centerY) - 9 * density);
        if (radius > 0) {
            hueGradient = new SweepGradient(centerX, centerY, HUES, null);
            saturationGradient = new RadialGradient(centerX, centerY, radius,
                Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (radius <= 0) {
            return;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(hueGradient);
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setShader(saturationGradient);
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setShader(null);
        paint.setColor(Color.BLACK);
        paint.setAlpha(Math.round(255 * (1 - hsv[2])));
        canvas.drawCircle(centerX, centerY, radius, paint);

        double angle = Math.toRadians(hsv[0]);
        float x = centerX + (float) Math.cos(angle) * hsv[1] * radius;
        float y = centerY + (float) Math.sin(angle) * hsv[1] * radius;
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.BLACK);
        paint.setStrokeWidth(3 * density);
        canvas.drawCircle(x, y, 5.5f * density, paint);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(1.5f * density);
        canvas.drawCircle(x, y, 5.5f * density, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - centerX;
        float y = event.getY() - centerY;
        float distance = (float) Math.hypot(x, y);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (radius <= 0 || distance > radius) {
                    return false;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                break;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return true;
        }
        if (distance > 0) {
            hsv[0] = ((float) Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
        }
        hsv[1] = Math.min(1, distance / radius);
        invalidate();
        if (onColorChanged != null) {
            onColorChanged.run();
        }
        return true;
    }

    @Override public boolean performClick() {
        return super.performClick();
    }
}
