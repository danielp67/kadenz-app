package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import fr.accentweb.kadenz.engine.GameConfig;

/** Jauge d'attaque : un segment par combo. Pleine = corail, sinon or. */
public class GaugeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int value;

    public GaugeView(Context c) { super(c); }
    public GaugeView(Context c, AttributeSet a) { super(c, a); }

    public void setValue(int v) {
        if (v != value) { value = v; invalidate(); }
    }

    @Override protected void onDraw(Canvas canvas) {
        int n = GameConfig.ATTACK_GAUGE_MAX;
        float gap = 6 * getResources().getDisplayMetrics().density;
        float w = (getWidth() - gap * (n - 1)) / n;
        float r = getHeight() / 2f;
        for (int i = 0; i < n; i++) {
            rect.set(i * (w + gap), 0, i * (w + gap) + w, getHeight());
            paint.setColor(i < value ? (value >= n ? Palette.CORAL : Palette.GOLD) : Palette.SURFACE_2);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
