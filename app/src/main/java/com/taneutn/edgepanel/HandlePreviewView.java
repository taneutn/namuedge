package com.taneutn.edgepanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public class HandlePreviewView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean rightSide = true;
    private int handleColor = Prefs.DEFAULT_HANDLE_COLOR;

    private static final int[] DOTS = {
            0xFFF48FB1, 0xFFB39DDB, 0xFF64B5F6, 0xFF66BB6A,
            0xFFF48FB1, 0xFFFFB74D, 0xFFFFFFFF, 0xFF5C9BFF
    };

    public HandlePreviewView(Context c) {
        super(c);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setState(boolean rightSide, int handleColor) {
        this.rightSide = rightSide;
        this.handleColor = handleColor;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        Context c = getContext();
        float cardW = Math.min(w * 0.42f, Ui.dp(c, 132));
        float cardH = h * 0.86f;
        float left = (w - cardW) / 2f;
        float top = (h - cardH) / 2f;
        RectF card = new RectF(left, top, left + cardW, top + cardH);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF2B2F37);
        paint.setShadowLayer(Ui.dp(c, 8), 0, Ui.dp(c, 3), 0x66000000);
        canvas.drawRoundRect(card, Ui.dp(c, 18), Ui.dp(c, 18), paint);
        paint.clearShadowLayer();

        // colored pills column (One UI style preview)
        float pillW = Math.min(cardW * 0.16f, Ui.dp(c, 18));
        float pillH = pillW * 0.72f;
        float gap = pillH * 0.48f;
        float total = DOTS.length * pillH + (DOTS.length - 1) * gap;
        float cx = rightSide ? card.right - cardW * 0.27f : card.left + cardW * 0.27f;
        float y = card.centerY() - total / 2f;
        for (int color : DOTS) {
            paint.setColor(color);
            RectF r = new RectF(cx - pillW / 2f, y, cx + pillW / 2f, y + pillH);
            canvas.drawRoundRect(r, pillH / 2f, pillH / 2f, paint);
            y += pillH + gap;
        }

        // outer edge handle
        float barW = Math.min(cardW * 0.06f, Ui.dp(c, 6));
        float barH = Math.min(cardH * 0.34f, Ui.dp(c, 58));
        float barLeft = rightSide ? card.right - Ui.dp(c, 2) : card.left - barW + Ui.dp(c, 2);
        barLeft = Math.max(2, Math.min(w - barW - 2, barLeft));
        RectF bar = new RectF(barLeft, card.centerY() - barH / 2f, barLeft + barW, card.centerY() + barH / 2f);
        paint.setColor(handleColor);
        canvas.drawRoundRect(bar, barW / 2f, barW / 2f, paint);
        paint.setColor(0x55FFFFFF);
        RectF hi = new RectF(barLeft + barW * 0.32f, bar.top + barH * 0.16f,
                barLeft + barW * 0.62f, bar.bottom - barH * 0.16f);
        canvas.drawRoundRect(hi, barW * 0.15f, barW * 0.15f, paint);
    }
}
