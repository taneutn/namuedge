package com.taneutn.edgepanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class PanelIconButton extends View {
    public static final int MODE_GRID = 0;
    public static final int MODE_EDIT = 1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mode = MODE_GRID;
    private boolean active;

    public PanelIconButton(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        setBackground(Ui.clickableCircle(0x00000000, c));
    }

    public void setMode(int mode) {
        this.mode = mode;
        invalidate();
    }

    public void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float s = Math.min(getWidth(), getHeight()) * 0.42f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? Ui.ACCENT : 0xFFFFFFFF);

        if (mode == MODE_GRID) {
            float dotR = s * 0.13f;
            float gap = s * 0.34f;
            for (int r = -1; r <= 1; r++) {
                for (int c = -1; c <= 1; c++) {
                    canvas.drawCircle(cx + c * gap, cy + r * gap, dotR, paint);
                }
            }
        } else {
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(45f);
            float halfW = s * 0.85f;
            float halfH = s * 0.20f;
            // pencil body
            RectF body = new RectF(-halfW * 0.72f, -halfH, halfW * 0.36f, halfH);
            canvas.drawRoundRect(body, halfH * 0.35f, halfH * 0.35f, paint);
            // tip
            Path tip = new Path();
            tip.moveTo(halfW * 0.36f, -halfH);
            tip.lineTo(halfW, 0f);
            tip.lineTo(halfW * 0.36f, halfH);
            tip.close();
            canvas.drawPath(tip, paint);
            // eraser cap gap
            Path cap = new Path();
            cap.addRoundRect(new RectF(-halfW, -halfH, -halfW * 0.82f, halfH), halfH * 0.3f, halfH * 0.3f, Path.Direction.CW);
            canvas.drawPath(cap, paint);
            canvas.restore();
        }
    }
}
