package com.taneutn.edgepanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class TransportButton extends View {
    public static final int MODE_PREV = 0;
    public static final int MODE_PLAY = 1;
    public static final int MODE_PAUSE = 2;
    public static final int MODE_NEXT = 3;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mode = MODE_PLAY;

    public TransportButton(Context c) {
        super(c);
        paint.setColor(0xFFF5F5F7);
        setClickable(true);
        setBackgroundColor(0x00000000);
    }

    public void setMode(int m) {
        if (mode != m) {
            mode = m;
            invalidate();
        }
    }

    public int getMode() { return mode; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float s = Math.min(w, h) * 0.42f;
        paint.setStyle(Paint.Style.FILL);

        if (mode == MODE_PLAY) {
            Path p = new Path();
            p.moveTo(cx - s * 0.55f, cy - s * 0.82f);
            p.lineTo(cx + s * 0.82f, cy);
            p.lineTo(cx - s * 0.55f, cy + s * 0.82f);
            p.close();
            canvas.drawPath(p, paint);
        } else if (mode == MODE_PAUSE) {
            float bw = s * 0.48f, gap = s * 0.34f, bh = s * 1.62f;
            RectF r1 = new RectF(cx - gap - bw, cy - bh / 2f, cx - gap, cy + bh / 2f);
            RectF r2 = new RectF(cx + gap, cy - bh / 2f, cx + gap + bw, cy + bh / 2f);
            float rad = bw * 0.28f;
            canvas.drawRoundRect(r1, rad, rad, paint);
            canvas.drawRoundRect(r2, rad, rad, paint);
        } else {
            boolean next = mode == MODE_NEXT;
            float dir = next ? 1f : -1f;
            // triangle
            Path p = new Path();
            float triCx = cx - dir * s * 0.18f;
            p.moveTo(triCx - s * 0.78f, cy - s * 0.74f);
            p.lineTo(triCx + s * 0.66f, cy);
            p.lineTo(triCx - s * 0.78f, cy + s * 0.74f);
            p.close();
            canvas.drawPath(p, paint);
            // bar
            float barX = cx + dir * s * 0.72f - s * 0.14f;
            RectF bar = new RectF(barX, cy - s * 0.74f, barX + s * 0.28f, cy + s * 0.74f);
            float rad = s * 0.12f;
            canvas.drawRoundRect(bar, rad, rad, paint);
        }
    }
}
