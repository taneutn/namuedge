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
import android.widget.Toast;

public class HandleView extends View {

    public interface Listener {
        void onHandleOpenRequested();
        int onHandleDragTo(int proposedWindowY);
        void onHandleDragFinished();
        void onHandleLongPress();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean rightSide = true;
    private int handleColor = Prefs.DEFAULT_HANDLE_COLOR;
    private Listener listener;

    private int windowY;
    private int touchSlop;
    private float downRawX, downRawY, downViewX, downViewY;
    private int downWindowY;
    private boolean dragging;
    private boolean opened;
    private boolean moved;
    private boolean longPressed;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!dragging && !opened && !moved && listener != null) {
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
        // View itself is transparent; only the drawn bar is visible.
        setBackgroundColor(0x00000000);
    }

    public void setListener(Listener l) { listener = l; }

    public void setState(boolean rightSide, int color) {
        this.rightSide = rightSide;
        this.handleColor = color;
        invalidate();
    }

    public void setWindowY(int y) { windowY = y; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        Context c = getContext();
        float barW = Ui.dp(c, 8);
        float insetV = Ui.dp(c, 3);
        float left = rightSide ? w - barW : 0f;
        float right = rightSide ? w : barW;
        RectF bar = new RectF(left, insetV, right, h - insetV);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.blend(handleColor, 0xE6));
        canvas.drawRoundRect(bar, barW / 2f, barW / 2f, paint);
        // subtle highlight on the outward side
        paint.setColor(0x66FFFFFF);
        float hiW = barW * 0.28f;
        float hiLeft = rightSide ? (right - barW * 0.62f) : (left + barW * 0.34f);
        RectF hi = new RectF(hiLeft, insetV + Ui.dp(c, 10), hiLeft + hiW, h - insetV - Ui.dp(c, 10));
        canvas.drawRoundRect(hi, hiW / 2f, hiW / 2f, paint);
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
                downViewX = ev.getX();
                downViewY = ev.getY();
                downWindowY = windowY;
                dragging = false;
                opened = false;
                moved = false;
                longPressed = false;
                removeCallbacks(longPressRunnable);
                postDelayed(longPressRunnable, 520);
                return true;

            case MotionEvent.ACTION_MOVE: {
                float dx = ev.getRawX() - downRawX;
                float dy = ev.getRawY() - downRawY;
                float adx = Math.abs(dx), ady = Math.abs(dy);
                if (!longPressed && !dragging && !opened && (adx > touchSlop || ady > touchSlop)) {
                    moved = true;
                    removeCallbacks(longPressRunnable);
                }
                if (!opened && !dragging && adx > touchSlop * 2 && adx > ady * 1.2f) {
                    float inward = rightSide ? -dx : dx;
                    if (inward > Ui.dp(getContext(), 22)) {
                        opened = true;
                        removeCallbacks(longPressRunnable);
                        listener.onHandleOpenRequested();
                        return true;
                    }
                }
                if (!opened && longPressed) {
                    // dragged down while long-press fired: just ignore open; treat as vertical drag
                }
                if (!opened && ady > touchSlop && ady >= adx) {
                    if (!dragging) {
                        dragging = true;
                        removeCallbacks(longPressRunnable);
                    }
                    int proposed = downWindowY + Math.round(dy);
                    int actual = listener.onHandleDragTo(proposed);
                    windowY = actual;
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                removeCallbacks(longPressRunnable);
                if (dragging) {
                    dragging = false;
                    listener.onHandleDragFinished();
                } else if (action == MotionEvent.ACTION_UP && !opened && !longPressed && !moved) {
                    listener.onHandleOpenRequested();
                }
                return true;
            }
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(longPressRunnable);
    }
}
