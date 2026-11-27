package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

/** Médaillon de fin de partie (DA) : anneau or/corail, éclats autour, couronne pour le vainqueur, sinon la place. */
public class VictoryBadgeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path crown = new Path();
    private boolean winner;
    private String place = "";

    public VictoryBadgeView(Context c) { super(c); }
    public VictoryBadgeView(Context c, AttributeSet a) { super(c, a); }

    /** @param placeText la place, déjà traduite et mise en forme (ex. "2e", "2nd", "第2") */
    public void setState(boolean winner, String placeText) {
        this.winner = winner;
        this.place = placeText == null ? "" : placeText;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float ring = Math.min(cx, cy) * 0.62f;

        // éclats autour du médaillon
        int[] sparks = {Palette.TEAL, Palette.CORAL, Palette.GOLD, 0xFF8B5CF6};
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.5f * d);
        for (int i = 0; i < 16; i++) {
            double a = Math.toRadians(i * 22.5 + 8);
            float r0 = ring + 12 * d + (i % 2) * 4 * d, r1 = r0 + 7 * d;
            paint.setColor(sparks[i % sparks.length]);
            paint.setAlpha(winner ? 255 : 110);
            c.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0,
                    cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, paint);
        }
        paint.setAlpha(255);

        // anneau dégradé
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Palette.SURFACE);
        c.drawCircle(cx, cy, ring, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * d);
        paint.setShader(new SweepGradient(cx, cy,
                winner ? new int[]{Palette.GOLD, Palette.CORAL, Palette.GOLD} : new int[]{Palette.TEAL, Palette.STROKE, Palette.TEAL}, null));
        c.drawCircle(cx, cy, ring, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.FILL);
        if (winner) {
            float w = ring * 1.0f, h = ring * 0.72f, x = cx - w / 2f, y = cy - h / 2f;
            crown.reset();
            crown.moveTo(x, y + h); crown.lineTo(x - w * 0.04f, y + h * 0.18f); crown.lineTo(x + w * 0.26f, y + h * 0.55f);
            crown.lineTo(cx, y); crown.lineTo(x + w * 0.74f, y + h * 0.55f); crown.lineTo(x + w * 1.04f, y + h * 0.18f);
            crown.lineTo(x + w, y + h); crown.close();
            paint.setColor(Palette.GOLD);
            c.drawPath(crown, paint);
        } else {
            paint.setColor(Palette.TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(ring * 0.78f);
            paint.setTypeface(Fonts.get(getContext(), "black"));
            c.drawText(place, cx, cy - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }
}
