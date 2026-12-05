package com.notriddle.budget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ScrollView;

public class TransferDragLayout extends FrameLayout {
    interface Listener {
        void onTransfer(long source, long destination);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final RectF bounds = new RectF();
    private final int[] location = new int[2];
    private final int[] origin = new int[2];
    private final float density = getResources().getDisplayMetrics().density;
    private final int accent = getContext().getColor(R.color.accent);
    private final int touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    private final DashPathEffect dash = new DashPathEffect(
        new float[] {2 * density, 5 * density}, 0);
    private final Runnable scrollFrame = this::scrollNearEdge;
    private ScrollView scroll;
    private GridView grid;
    private Listener listener;
    private long sourceId = AdapterView.INVALID_ROW_ID;
    private long targetId = AdapterView.INVALID_ROW_ID;
    private View sourceHandle;
    private float sourceX;
    private float sourceY;
    private float downX;
    private float downY;
    private float pointerX;
    private float pointerY;
    private boolean tracking;
    private boolean dragging;

    public TransferDragLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setup(ScrollView scroll, GridView grid, Listener listener) {
        this.scroll = scroll;
        this.grid = grid;
        this.listener = listener;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN || grid == null) {
            return false;
        }
        cancelTransfer();
        View card = cardAt(event.getX(), event.getY());
        if (card == null) {
            return false;
        }
        View handle = card.findViewById(R.id.transfer_handle);
        locate(handle);
        if (!bounds.contains(event.getX(), event.getY())) {
            return false;
        }
        sourceId = idOf(card);
        sourceHandle = handle;
        sourceX = bounds.centerX();
        sourceY = bounds.centerY();
        downX = pointerX = event.getX();
        downY = pointerY = event.getY();
        tracking = true;
        getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!tracking) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                pointerX = event.getX();
                pointerY = event.getY();
                if (!dragging && Math.hypot(pointerX - downX, pointerY - downY) > touchSlop) {
                    dragging = true;
                    postOnAnimation(scrollFrame);
                }
                if (dragging) {
                    updateTarget(true);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    pointerX = event.getX();
                    pointerY = event.getY();
                    updateTarget(false);
                    finishDrop();
                } else {
                    View handle = sourceHandle;
                    cancelTransfer();
                    handle.performClick();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                cancelTransfer();
                break;
        }
        return true;
    }

    private void updateTarget(boolean moving) {
        View card = cardAt(pointerX, pointerY);
        long id = card == null ? AdapterView.INVALID_ROW_ID : idOf(card);
        long nextTarget = id == sourceId ? AdapterView.INVALID_ROW_ID : id;
        if (moving && nextTarget != targetId && nextTarget != AdapterView.INVALID_ROW_ID) {
            performHapticFeedback(Build.VERSION.SDK_INT >= 34
                ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                : HapticFeedbackConstants.CLOCK_TICK);
        }
        targetId = nextTarget;
        invalidate();
    }

    private void scrollNearEdge() {
        if (!dragging) {
            return;
        }
        float edge = 52 * density;
        float distance = pointerY < edge ? pointerY - edge
            : Math.max(0, pointerY - (getHeight() - edge));
        int step = Math.round(Math.max(-18 * density, Math.min(18 * density, distance / 5)));
        if (step != 0) {
            int oldY = scroll.getScrollY();
            scroll.scrollBy(0, step);
            if (scroll.getScrollY() != oldY) {
                updateTarget(true);
            }
        }
        postOnAnimation(scrollFrame);
    }

    private void finishDrop() {
        long from = sourceId;
        long to = targetId;
        boolean valid = cardFor(from) != null && cardFor(to) != null;
        cancelTransfer();
        if (valid) {
            performHapticFeedback(Build.VERSION.SDK_INT >= 34
                ? HapticFeedbackConstants.SEGMENT_TICK
                : HapticFeedbackConstants.VIRTUAL_KEY);
            listener.onTransfer(from, to);
        }
    }

    void cancelTransfer() {
        if (tracking && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        tracking = false;
        dragging = false;
        sourceId = targetId = AdapterView.INVALID_ROW_ID;
        sourceHandle = null;
        removeCallbacks(scrollFrame);
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        cancelTransfer();
        super.onDetachedFromWindow();
    }

    private View cardAt(float x, float y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return null;
        }
        locate(grid);
        int position = grid.pointToPosition((int) (x - bounds.left), (int) (y - bounds.top));
        return position == AdapterView.INVALID_POSITION ? null
            : grid.getChildAt(position - grid.getFirstVisiblePosition());
    }

    private long idOf(View card) {
        int position = grid.getPositionForView(card);
        return grid.getItemIdAtPosition(position);
    }

    private View cardFor(long id) {
        if (id != AdapterView.INVALID_ROW_ID) {
            for (int i = 0; i < grid.getChildCount(); i++) {
                View card = grid.getChildAt(i);
                if (grid.getItemIdAtPosition(grid.getFirstVisiblePosition() + i) == id) {
                    return card;
                }
            }
        }
        return null;
    }

    private void locate(View view) {
        getLocationInWindow(origin);
        view.getLocationInWindow(location);
        int x = location[0] - origin[0];
        int y = location[1] - origin[1];
        bounds.set(x, y, x + view.getWidth(), y + view.getHeight());
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!dragging) {
            return;
        }
        highlight(canvas, cardFor(sourceId), false);
        highlight(canvas, cardFor(targetId), true);
        View source = cardFor(sourceId);
        if (source != null) {
            locate(source.findViewById(R.id.transfer_handle));
            sourceX = bounds.centerX();
            sourceY = bounds.centerY();
        }
        drawArrow(canvas, pointerX, pointerY);
    }

    private void highlight(Canvas canvas, View card, boolean target) {
        if (card == null) {
            return;
        }
        locate(card);
        bounds.inset(density, density);
        paint.setColor(accent);
        paint.setAlpha(target ? 44 : 22);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(bounds, 3 * density, 3 * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setAlpha(target ? 255 : 175);
        paint.setStrokeWidth((target ? 2.5f : 1.5f) * density);
        canvas.drawRoundRect(bounds, 3 * density, 3 * density, paint);
    }

    private void drawArrow(Canvas canvas, float x, float y) {
        float dx = x - sourceX;
        float dy = y - sourceY;
        float length = (float) Math.hypot(dx, dy);
        if (length < 12 * density) {
            return;
        }
        float head = 9 * density;
        float ux = dx / length;
        float uy = dy / length;
        paint.setColor(accent);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setPathEffect(dash);
        canvas.drawLine(sourceX, sourceY, x, y, paint);
        paint.setPathEffect(null);
        arrow.reset();
        arrow.moveTo(x - head * ux + head * 0.55f * uy, y - head * uy - head * 0.55f * ux);
        arrow.lineTo(x, y);
        arrow.lineTo(x - head * ux - head * 0.55f * uy, y - head * uy + head * 0.55f * ux);
        canvas.drawPath(arrow, paint);
    }
}
