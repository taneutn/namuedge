package com.taneutn.edgepanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
    private float outerRadiusDp = 4f;
    private float innerRadiusDp = 4f;
    private float sizeFactor = 1f;

    public HandlePreviewView(Context c) {
        super(c);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setState(boolean rightSide, int handleColor, int transparency, float widthDp,
                         int borderColor, float borderWidthDp, float outerRadiusDp, float innerRadiusDp, float sizeFactor) {
        this.rightSide = rightSide;
        this.handleColor = handleColor;
        this.transparency = Math.max(0, Math.min(90, transparency));
        this.widthDp = Math.max(2f, Math.min(64f, widthDp));
        this.borderColor = borderColor | 0xFF000000;
        this.borderWidthDp = Math.max(0f, Math.min(6f, borderWidthDp));
        this.outerRadiusDp = Math.max(0f, Math.min(32f, outerRadiusDp));
        this.innerRadiusDp = Math.max(0f, Math.min(32f, innerRadiusDp));
        this.sizeFactor = Math.max(0.5f, Math.min(6f, sizeFactor));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        Context c = getContext();
        float cardW = Math.min(w * 0.44f, Ui.dp(c, 132));
        float cardH = h * 0.84f;
        float left = (w - cardW) / 2f;
        float top = (h - cardH) / 2f;
        RectF card = new RectF(left, top, left + cardW, top + cardH);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF313B3E);
        paint.setShadowLayer(Ui.dp(c, 8), 0, Ui.dp(c, 3), 0x66000000);
        canvas.drawRoundRect(card, Ui.dp(c, 18), Ui.dp(c, 18), paint);
        paint.clearShadowLayer();

        // Simple solid single-color handle preview (no stripes / multicolor pattern)
        float barW = Math.max(Ui.dp(c, 3), Math.min(Ui.dp(c, widthDp * 0.78f), cardW * 0.42f));
        float baseH = cardH * 0.34f;
        float barH = Math.max(Ui.dp(c, 10), Math.min(cardH * 0.94f, baseH * sizeFactor));
        float barLeft = rightSide ? card.right - Ui.dp(c, 2) : card.left - barW + Ui.dp(c, 2);
        barLeft = Math.max(2, Math.min(w - barW - 2, barLeft));
        float barTop = card.centerY() - barH / 2f;
        RectF bar = new RectF(barLeft, barTop, barLeft + barW, barTop + barH);

        float maxR = Math.min(bar.width(), bar.height()) / 2f;
        float outerR = Math.min(Ui.dp(c, outerRadiusDp * 0.8f), maxR);
        float innerR = Math.min(Ui.dp(c, innerRadiusDp * 0.8f), maxR);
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
            float bw = Math.min(Ui.dp(c, Math.max(1f, borderWidthDp * 0.8f)), Math.min(bar.width(), bar.height()) / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(Ui.blend(borderColor, alpha));
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
