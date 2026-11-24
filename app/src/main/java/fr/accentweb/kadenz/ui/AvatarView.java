package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Avatar rond : initiale du joueur dans un anneau de sa couleur (pas de photos dans cette version). */
public class AvatarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String initial = "?";
    private int color = Palette.TEAL;

    public AvatarView(Context c) { super(c); }
    public AvatarView(Context c, AttributeSet a) { super(c, a); }

    public void set(String name, int ringColor) {
        initial = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        color = ringColor;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 1.5f * d;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Palette.SURFACE_2);
        c.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * d);
        paint.setColor(color);
        c.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Palette.TEXT);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(r * 1.0f);
        paint.setTypeface(Fonts.get(getContext(), "bold"));
        c.drawText(initial, cx, cy - (paint.ascent() + paint.descent()) / 2f, paint);
    }
}
