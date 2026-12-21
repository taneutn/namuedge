package com.taneutn.edgepanel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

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
    private float cornerRadiusDp = 4f;
    private float outerRadiusDp = 4f;
    private float innerRadiusDp = 4f;
    private int restHiddenPx = 0;
    private Listener listener;

    private int windowY;
    private int touchSlop;
    private float downRawX, downRawY;
    private int downWindowY;
    private long downTimeMs;
    private boolean dragging;
    private boolean swiping;
    private boolean moved;
    private boolean longPressed;
    private float swipeProgress;
    private float panelPushProgress = 0f;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!dragging && !swiping && !moved && listener != null) {
                longPressed = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                listener.onHandleLongPress();
                animate().cancel();
                animate().scaleX(1.18f).scaleY(1.18f).setDuration(150)
                        .setInterpolator(new OvershootInterpolator(1.5f)).start();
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
                         int borderColor, float borderWidthDp, float outerRadiusDp, float innerRadiusDp) {
        this.rightSide = rightSide;
        this.handleColor = color;
        this.transparency = Math.max(0, Math.min(90, transparency));
        this.widthDp = Math.max(2f, Math.min(64f, widthDp));
        this.borderColor = borderColor | 0xFF000000;
        this.borderWidthDp = Math.max(0f, Math.min(6f, borderWidthDp));
        this.outerRadiusDp = Math.max(0f, Math.min(32f, outerRadiusDp));
        this.innerRadiusDp = Math.max(0f, Math.min(32f, innerRadiusDp));
        this.cornerRadiusDp = this.outerRadiusDp;
        updatePivot();
        invalidate();
    }

    public void setWindowY(int y) { windowY = y; }

    public void setRestHidden(int px) { restHiddenPx = Math.max(0, px); }

    private float inwardRestTranslation() {
        return (rightSide ? -1f : 1f) * restHiddenPx;
    }

    private void updatePivot() {
        setPivotX(rightSide ? getWidth() : 0f);
        setPivotY(getHeight() / 2f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updatePivot();
    }

    private float wallPushDistance() {
        int w = getWidth() > 0 ? getWidth() : Ui.dp(getContext(), 68);
        return (rightSide ? 1f : -1f) * w;
    }

    /** Called while swiping the panel open: handle is pushed toward the wall with the panel. */
    public void setHandlePanelProgress(float progress) {
        panelPushProgress = Math.max(0f, Math.min(1f, progress));
        float rest = inwardRestTranslation();
        float wall = wallPushDistance();
        setTranslationX(rest + (wall - rest) * panelPushProgress);
    }

    public void animateHandlePanelState(boolean panelOpen) {
        animate().cancel();
        float rest = inwardRestTranslation();
        float wall = wallPushDistance();
        if (panelOpen) {
            animate().scaleX(1f).scaleY(1f).translationX(wall).setDuration(300)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } else {
            // Panel closed: handle smoothly slides out from the wall (right -> left)
            setTranslationX(wall);
            animate().scaleX(1f).scaleY(1f).translationX(rest).setDuration(420)
                    .setInterpolator(new OvershootInterpolator(1.4f)).start();
        }
    }
    private void bounceBack() {
        animate().cancel();
        animate().scaleX(1f).scaleY(1f).translationX(0f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(2.2f)).start();
    }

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
        float maxR = Math.min(bar.width(), bar.height()) / 2f;
        float outerR = Math.min(Ui.dp(c, outerRadiusDp), maxR);
        float innerR = Math.min(Ui.dp(c, innerRadiusDp), maxR);
        float tl, tr, br, bl;
        if (rightSide) { tl = innerR; tr = outerR; br = outerR; bl = innerR; }
        else { tl = outerR; tr = innerR; br = innerR; bl = outerR; }

        Path path = new Path();
        path.moveTo(bar.left + tl, bar.top);
        path.lineTo(bar.right - tr, bar.top);
        path.quadTo(bar.right, bar.top, bar.right, bar.top + tr);
        path.lineTo(bar.right, bar.bottom - br);
        path.quadTo(bar.right, bar.bottom, bar.right - br, bar.bottom);
        path.lineTo(bar.left + bl, bar.bottom);
        path.quadTo(bar.left, bar.bottom, bar.left, bar.bottom - bl);
        path.lineTo(bar.left, bar.top + tl);
        path.quadTo(bar.left, bar.top, bar.left + tl, bar.top);
        path.close();

        int alpha = Math.round(255f * (100 - transparency) / 100f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.blend(handleColor, alpha));
        canvas.drawPath(path, paint);

        if (borderWidthDp > 0f) {
            float bw = Math.min(Ui.dp(c, borderWidthDp), Math.min(bar.width(), bar.height()) / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(Ui.blend(borderColor, alpha));
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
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
                downTimeMs = android.os.SystemClock.uptimeMillis();
                dragging = false;
                swiping = false;
                moved = false;
                longPressed = false;
                swipeProgress = 0f;
                removeCallbacks(longPressRunnable);
                postDelayed(longPressRunnable, 450);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                animate().cancel();
                animate().scaleX(1.14f).scaleY(1.12f).translationX(inwardRestTranslation()).setDuration(170)
                        .setInterpolator(new OvershootInterpolator(1.6f)).start();
                return true;

            case MotionEvent.ACTION_MOVE: {
                if (longPressed) return true;
                float dx = ev.getRawX() - downRawX;
                float dy = ev.getRawY() - downRawY;
                float adx = Math.abs(dx), ady = Math.abs(dy);
                float inward = rightSide ? -dx : dx;
                if (swiping) {
                    swipeProgress = swipeProgressForInward(inward);
                    float grow = 1.14f + 0.14f * swipeProgress;
                    setScaleX(grow);
                    setScaleY(1.12f + 0.06f * swipeProgress);
                    float rest = inwardRestTranslation();
                    float wall = wallPushDistance();
                    setTranslationX(rest + (wall - rest) * Math.min(1f, swipeProgress * 1.15f));
                    listener.onHandleSwipeProgress(swipeProgress);
                    return true;
                }
                if (dragging) {
                    int actual = listener.onHandleDragTo(downWindowY + Math.round(dy));
                    windowY = actual;
                    return true;
                }
                if (!moved && (adx > touchSlop * 4f || ady > touchSlop * 4f)) {
                    if (inward > 0 && adx >= ady * 0.85f) {
                        moved = true;
                        removeCallbacks(longPressRunnable);
                        swiping = true;
                        swipeProgress = swipeProgressForInward(inward);
                        listener.onHandleSwipeStart();
                        listener.onHandleSwipeProgress(swipeProgress);
                    } else if (ady > touchSlop && ady > adx * 1.1f) {
                        moved = true;
                        removeCallbacks(longPressRunnable);
                        dragging = true;
                        int actual = listener.onHandleDragTo(downWindowY + Math.round(dy));
                        windowY = actual;
                    }
                    // Otherwise: finger jitter / ambiguous movement - keep long-press timer alive.
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                removeCallbacks(longPressRunnable);
                boolean cancelled = action == MotionEvent.ACTION_CANCEL;
                long held = android.os.SystemClock.uptimeMillis() - downTimeMs;
                if (!longPressed && !swiping && !dragging && !cancelled && held >= 450) {
                    longPressed = true;
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    listener.onHandleLongPress();
                }
                if (swiping) {
                    swiping = false;
                    bounceBack();
                    listener.onHandleSwipeEnd(swipeProgress, cancelled);
                } else if (dragging) {
                    dragging = false;
                    bounceBack();
                    listener.onHandleDragFinished();
                } else {
                    bounceBack();
                }
                // Tap alone does NOT open the panel: only slide from the edge opens it.
                return true;
            }
        }
        return super.onTouchEvent(ev);
    }

    private float swipeProgressForInward(float inwardPx) {
        float max = Ui.dp(getContext(), 200f);
        return Math.max(0f, Math.min(1f, (inwardPx - touchSlop) / max));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(longPressRunnable);
        animate().cancel();
    }
}
