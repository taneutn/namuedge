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
    private int transparency = 15;
    private float widthDp = 8f;
    private int borderColor = Prefs.DEFAULT_BORDER_COLOR;
    private float borderWidthDp = 0f;

    private static final int[] DOTS = {
            0xFF4C9BFF, 0xFF8FD6A5, 0xFFD0380F, 0xFFFF8A66,
            0xFFA9B5B6, 0xFFF2B84B, 0xFFFFFFFF, 0xFF4C9BFF
    };

    public HandlePreviewView(Context c) {
        super(c);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setState(boolean rightSide, int handleColor, int transparency, float widthDp,
                         int borderColor, float borderWidthDp) {
        this.rightSide = rightSide;
        this.handleColor = handleColor;
        this.transparency = Math.max(0, Math.min(90, transparency));
        this.widthDp = Math.max(4f, Math.min(16f, widthDp));
        this.borderColor = borderColor | 0xFF000000;
        this.borderWidthDp = Math.max(0f, Math.min(6f, borderWidthDp));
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
        paint.setColor(0xFF313B3E);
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

        // outer edge handle (preview scaled width + transparency)
        float barW = Ui.dp(c, Math.max(3f, widthDp * 0.75f));
        barW = Math.min(barW, cardW * 0.16f);
        float barH = Math.min(cardH * 0.34f, Ui.dp(c, 58));
        float barLeft = rightSide ? card.right - Ui.dp(c, 2) : card.left - barW + Ui.dp(c, 2);
        barLeft = Math.max(2, Math.min(w - barW - 2, barLeft));
        RectF bar = new RectF(barLeft, card.centerY() - barH / 2f, barLeft + barW, card.centerY() + barH / 2f);
        int alpha = Math.round(255f * (100 - transparency) / 100f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.blend(handleColor, alpha));
        canvas.drawRoundRect(bar, barW / 2f, barW / 2f, paint);
        if (borderWidthDp > 0f) {
            float bw = Math.min(Ui.dp(c, Math.max(1f, borderWidthDp * 0.75f)), bar.width() / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(Ui.blend(borderColor, alpha));
            RectF strokeRect = new RectF(bar.left + bw / 2f, bar.top + bw / 2f, bar.right - bw / 2f, bar.bottom - bw / 2f);
            canvas.drawRoundRect(strokeRect, barW / 2f, barW / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(Ui.blend(0xFFFFFF, Math.round(alpha * 0.4f)));
        float hiPad = Math.min(barW * 0.3f, Ui.dp(c, borderWidthDp * 0.75f));
        float hiW = Math.max(1f, barW * 0.28f - hiPad * 0.4f);
        float hiLeft = rightSide ? (bar.right - barW * 0.62f) : (bar.left + barW * 0.34f);
        RectF hi = new RectF(hiLeft, bar.top + barH * 0.16f + hiPad, hiLeft + hiW, bar.bottom - barH * 0.16f - hiPad);
        canvas.drawRoundRect(hi, hiW / 2f, hiW / 2f, paint);
    }
}
