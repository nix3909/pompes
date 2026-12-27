package fr.perso.pompes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Affiche l'image de la caméra (en miroir) avec des traits sur le corps : rouge, jaune ou vert. */
final class BodyView extends View {
    static final int RED = 0xFFFF3B5C, YELLOW = 0xFFFFD166, GREEN = 0xFF3DFFC0;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap frame;
    private float[][][] lines = new float[0][][];
    private int color = RED;
    private boolean mirror = true;

    BodyView(Context c) {
        super(c);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    void mirror(boolean on) { mirror = on; }

    /** lines : des chaînes de points {x, y} dans les pixels de l'image. */
    void show(Bitmap picture, float[][][] chains, int newColor) {
        frame = picture; lines = chains; color = newColor;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (frame == null) return;
        float k = Math.min(getWidth() / (float) frame.getWidth(), getHeight() / (float) frame.getHeight());
        float left = (getWidth() - frame.getWidth() * k) / 2, top = (getHeight() - frame.getHeight() * k) / 2;
        canvas.save();
        if (mirror) canvas.scale(-1, 1, getWidth() / 2f, 0);
        canvas.drawBitmap(frame, null, new RectF(left, top, left + frame.getWidth() * k, top + frame.getHeight() * k), image);
        line.setColor(color);
        line.setStrokeWidth(Ui.dp(getContext(), 7));
        for (float[][] chain : lines) {
            for (int i = 0; i < chain.length; i++) {
                float x = left + chain[i][0] * k, y = top + chain[i][1] * k;
                if (i > 0) canvas.drawLine(left + chain[i - 1][0] * k, top + chain[i - 1][1] * k, x, y, line);
                canvas.drawCircle(x, y, Ui.dp(getContext(), 8), line);
            }
        }
        canvas.restore();
        // Cadre autour de l'écran, pour voir la couleur de loin.
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(getContext(), 12));
        canvas.drawRect(0, 0, getWidth(), getHeight(), line);
        line.setStyle(Paint.Style.FILL);
    }
}
