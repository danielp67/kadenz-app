package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * Calque d'effets d'attaque posé par-dessus le plateau (ne capte aucun appui).
 *  - Attaque REÇUE : flash corail qui borde l'écran, bandeau "ATTAQUE !" avec "+1 carte" (le plateau tremble, voir GameActivity).
 *  - Attaque ENVOYÉE : un trait de lumière part du bouton vers la ligne de l'adversaire visé et éclate en anneau.
 * Tout est dessiné au Canvas, sans image ni dépendance.
 */
public class AttackFxView extends View {
    private static final long HIT_MS = 1400, SHOT_MS = 480, BURST_MS = 560, SENT_MS = 1500;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;

    private long hitAt = -1;
    private String hitTitle = "", hitSub = "";
    private long shotAt = -1, burstAt = -1, sentAt = -1;
    private float sx, sy, tx, ty;
    private String sentText = "";

    public AttackFxView(Context c) { this(c, null); }

    public AttackFxView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
    }

    private static long now() { return SystemClock.uptimeMillis(); }

    /** Je suis attaqué. */
    public void playIncoming(String title, String sub) {
        hitAt = now(); hitTitle = title; hitSub = sub;
        postInvalidateOnAnimation();
    }

    /** J'attaque : coordonnées relatives à ce calque. */
    public void playOutgoing(float fromX, float fromY, float toX, float toY, String banner) {
        sx = fromX; sy = fromY; tx = toX; ty = toY;
        shotAt = now(); burstAt = -1; sentAt = shotAt; sentText = banner;
        postInvalidateOnAnimation();
    }

    private static float easeOut(float k) { float i = 1 - k; return 1 - i * i * i; }

    @Override protected void onDraw(Canvas c) {
        long t = now();
        boolean more = false;
        float w = getWidth(), h = getHeight();

        // ---- attaque reçue
        if (hitAt >= 0) {
            float k = (t - hitAt) / (float) HIT_MS;
            if (k >= 1f) hitAt = -1;
            else {
                more = true;
                float fade = (float) Math.pow(1 - k, 1.3);
                float pulse = 0.78f + 0.22f * (float) Math.cos(k * Math.PI * 5);       // deux ou trois battements
                int edge = ((int) (200 * fade * pulse)) << 24 | (Palette.CORAL & 0x00FFFFFF);
                int mid = ((int) (60 * fade * pulse)) << 24 | (Palette.CORAL & 0x00FFFFFF);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * 0.75f,
                        new int[]{0x00000000, mid, edge}, new float[]{0.45f, 0.75f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);
                drawBanner(c, k, fade, w, h);
            }
        }

        // ---- tir sortant
        if (shotAt >= 0) {
            float k = (t - shotAt) / (float) SHOT_MS;
            if (k >= 1f) { shotAt = -1; burstAt = t; }
            else {
                more = true;
                for (int i = 6; i >= 0; i--) {                                         // tête + traînée
                    float kk = Math.max(0f, k - i * 0.035f);
                    float e = easeOut(kk);
                    float x = sx + (tx - sx) * e, y = sy + (ty - sy) * e;
                    float a = (1f - i / 7f);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor((((int) (255 * a)) << 24) | ((i < 2 ? Palette.GOLD : Palette.CORAL) & 0x00FFFFFF));
                    c.drawCircle(x, y, (9 - i) * dp, p);
                }
            }
        }
        if (burstAt >= 0) {
            float k = (t - burstAt) / (float) BURST_MS;
            if (k >= 1f) burstAt = -1;
            else {
                more = true;
                float r = 8 * dp + 56 * dp * easeOut(k);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, 5 * dp * (1 - k)));
                p.setColor((((int) (255 * (1 - k))) << 24) | (Palette.GOLD & 0x00FFFFFF));
                c.drawCircle(tx, ty, r, p);
                for (int i = 0; i < 10; i++) {                                         // étincelles
                    double a = Math.toRadians(i * 36);
                    float r0 = r * 0.6f, r1 = r * 1.05f;
                    c.drawLine(tx + (float) Math.cos(a) * r0, ty + (float) Math.sin(a) * r0,
                            tx + (float) Math.cos(a) * r1, ty + (float) Math.sin(a) * r1, p);
                }
            }
        }
        if (sentAt >= 0) {
            float k = (t - sentAt) / (float) SENT_MS;
            if (k >= 1f) sentAt = -1;
            else {
                more = true;
                float a = 1f - k * k;
                drawText(c, sentText, w / 2f, h * 0.30f - 14 * dp * k, 15 * dp, Palette.TEAL, a, 1f);
            }
        }
        if (more) postInvalidateOnAnimation();
    }

    /** Bandeau central : arrive en grossissant avec un petit rebond, reste, puis s'estompe. */
    private void drawBanner(Canvas c, float k, float fade, float w, float h) {
        float in = Math.min(1f, k / 0.18f);
        float back = 1f + 0.35f * (1f - in) * (1f - in) * (float) Math.sin(in * Math.PI);   // rebond d'arrivée
        float scale = (0.6f + 0.4f * in) * back;
        float alpha = k < 0.6f ? 1f : Math.max(0f, 1f - (k - 0.6f) / 0.4f);
        drawText(c, hitTitle, w / 2f, h * 0.40f, 38 * dp, Palette.CORAL, alpha, scale);
        drawText(c, hitSub, w / 2f, h * 0.40f + 34 * dp, 16 * dp, Palette.TEXT, alpha, scale);
    }

    private void drawText(Canvas c, String text, float cx, float cy, float size, int color, float alpha, float scale) {
        if (text == null || text.isEmpty()) return;
        c.save();
        c.scale(scale, scale, cx, cy);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size);
        p.setTypeface(Fonts.get(getContext(), "black"));
        float y = cy - (p.ascent() + p.descent()) / 2f;
        p.setStyle(Paint.Style.STROKE);                                                  // contour sombre : lisible sur tous les fonds
        p.setStrokeWidth(size * 0.16f);
        p.setColor(((int) (230 * alpha) << 24) | (Palette.BG & 0x00FFFFFF));
        c.drawText(text, cx, y, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(((int) (255 * alpha) << 24) | (color & 0x00FFFFFF));
        c.drawText(text, cx, y, p);
        c.restore();
    }
}
