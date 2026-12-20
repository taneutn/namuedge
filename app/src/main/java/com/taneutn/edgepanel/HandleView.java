package com.taneutn.edgepanel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

public class HandleView extends View {

    public interface Listener {
        void onHandleSwipeStart();
        void onHandleSwipeProgress(float progress);
        void onHandleSwipeEnd(float progress, boolean cancelled);
        int onHandleDragTo(int proposedWindowY);
        void onHandleDragFinished();
        void onHandleLongPress();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean rightSide = true;
    private int handleColor = Prefs.DEFAULT_HANDLE_COLOR;
    private int transparency = 15;
    private float widthDp = 8f;
    private int borderColor = Prefs.DEFAULT_BORDER_COLOR;
    private float borderWidthDp = 0f;
    private Listener listener;

    private int windowY;
    private int touchSlop;
    private float downRawX, downRawY;
    private int downWindowY;
    private boolean dragging;
    private boolean swiping;
    private boolean moved;
    private boolean longPressed;
    private float swipeProgress;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!dragging && !swiping && !moved && listener != null) {
                longPressed = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                listener.onHandleLongPress();
            }
        }
    };

    public HandleView(Context c) {
        super(c);
        setClickable(true);
        setFocusable(false);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        setBackgroundColor(0x00000000);
    }

    public void setListener(Listener l) { listener = l; }

    public void setState(boolean rightSide, int color, int transparency, float widthDp,
                         int borderColor, float borderWidthDp) {
        this.rightSide = rightSide;
        this.handleColor = color;
        this.transparency = Math.max(0, Math.min(90, transparency));
        this.widthDp = Math.max(4f, Math.min(16f, widthDp));
        this.borderColor = borderColor | 0xFF000000;
        this.borderWidthDp = Math.max(0f, Math.min(6f, borderWidthDp));
        invalidate();
    }

    public void setWindowY(int y) { windowY = y; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        Context c = getContext();
        float barW = Math.min(Ui.dp(c, widthDp), w);
        float insetV = Ui.dp(c, 3);
        float left = rightSide ? w - barW : 0f;
        float right = rightSide ? w : barW;
        RectF bar = new RectF(left, insetV, right, h - insetV);
        int alpha = Math.round(255f * (100 - transparency) / 100f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.blend(handleColor, alpha));
        canvas.drawRoundRect(bar, barW / 2f, barW / 2f, paint);
        float bw = 0f;
        if (borderWidthDp > 0f) {
            bw = Math.min(Ui.dp(c, borderWidthDp), barW / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(Ui.blend(borderColor, alpha));
            RectF strokeRect = new RectF(bar.left + bw / 2f, bar.top + bw / 2f, bar.right - bw / 2f, bar.bottom - bw / 2f);
            canvas.drawRoundRect(strokeRect, barW / 2f, barW / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(Ui.blend(0xFFFFFF, Math.round(alpha * 0.4f)));
        float hiW = Math.max(1f, barW * 0.28f - bw * 0.3f);
        float hiLeft = rightSide ? (right - barW * 0.62f) : (left + barW * 0.34f);
        RectF hi = new RectF(hiLeft, insetV + Ui.dp(c, 10) + bw, hiLeft + hiW, h - insetV - Ui.dp(c, 10) - bw);
        if (hi.bottom > hi.top) {
            canvas.drawRoundRect(hi, hiW / 2f, hiW / 2f, paint);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (listener == null) return false;
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downRawX = ev.getRawX();
                downRawY = ev.getRawY();
                downWindowY = windowY;
                dragging = false;
                swiping = false;
                moved = false;
                longPressed = false;
                swipeProgress = 0f;
                removeCallbacks(longPressRunnable);
                postDelayed(longPressRunnable, 520);
                return true;

            case MotionEvent.ACTION_MOVE: {
                if (longPressed) return true;
                float dx = ev.getRawX() - downRawX;
                float dy = ev.getRawY() - downRawY;
                float adx = Math.abs(dx), ady = Math.abs(dy);
                float inward = rightSide ? -dx : dx;
                if (swiping) {
                    swipeProgress = swipeProgressForInward(inward);
                    listener.onHandleSwipeProgress(swipeProgress);
                    return true;
                }
                if (dragging) {
                    int actual = listener.onHandleDragTo(downWindowY + Math.round(dy));
                    windowY = actual;
                    return true;
                }
                if (!moved && (adx > touchSlop || ady > touchSlop)) {
                    moved = true;
                    removeCallbacks(longPressRunnable);
                    if (inward > 0 && adx >= ady * 0.85f) {
                        swiping = true;
                        swipeProgress = swipeProgressForInward(inward);
                        listener.onHandleSwipeStart();
                        listener.onHandleSwipeProgress(swipeProgress);
                    } else if (ady > touchSlop && ady > adx * 1.1f) {
                        dragging = true;
                        int actual = listener.onHandleDragTo(downWindowY + Math.round(dy));
                        windowY = actual;
                    }
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                removeCallbacks(longPressRunnable);
                boolean cancelled = action == MotionEvent.ACTION_CANCEL;
                if (swiping) {
                    swiping = false;
                    listener.onHandleSwipeEnd(swipeProgress, cancelled);
                } else if (dragging) {
                    dragging = false;
                    listener.onHandleDragFinished();
                }
                // Tap alone does NOT open the panel: only slide from the edge opens it.
                return true;
            }
        }
        return super.onTouchEvent(ev);
    }

    private float swipeProgressForInward(float inwardDpPx) {
        float max = Ui.dp(getContext(), 200f);
        return Math.max(0f, Math.min(1f, (inwardDpPx - touchSlop) / max));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(longPressRunnable);
    }
}
