package com.taneutn.edgepanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

public class DottedLineView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DottedLineView(Context c) {
        super(c);
        paint.setColor(0x55FFFFFF);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float h = getHeight();
        float cy = h / 2f;
        float r = Math.max(1f, Ui.dp(getContext(), 0.9f));
        float gap = Ui.dp(getContext(), 5f);
        float x = r;
        float w = getWidth();
        while (x <= w - r) {
            canvas.drawCircle(x, cy, r, paint);
            x += gap;
        }
    }
}
