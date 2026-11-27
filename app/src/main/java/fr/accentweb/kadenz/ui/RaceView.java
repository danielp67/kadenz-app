package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.session.RoundResult;

import java.util.ArrayList;
import java.util.List;

/**
 * "Progression joueurs" (écran de la DA) : une ligne par joueur avec avatar, nom, barre et cartes restantes.
 * Les adversaires sont des REPRÉSENTATIONS DISTANTES (section 51.0) : on n'affiche que leur progression.
 * Un adversaire IA est toujours marqué "IA".
 */
public class RaceView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path crown = new Path();
    private final float dp;
    private List<RoundResult.Row> rows = new ArrayList<>();

    public RaceView(Context c) { this(c, null); }
    public RaceView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
    }

    public void setRows(List<RoundResult.Row> newRows) {
        boolean sizeChanged = newRows.size() != rows.size();
        this.rows = newRows;
        if (sizeChanged) requestLayout();      // la hauteur ne change que si le nombre de joueurs change
        invalidate();
    }

    private float rowH() { return 40 * dp; }

    /** Centre vertical de la ligne du joueur n°index (pour viser sa ligne avec l'effet d'attaque). */
    public float rowCenterY(int index) { return index * rowH() + 2 * dp + rowH() / 2f; }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = View.MeasureSpec.getSize(wSpec);
        int h = (int) (rowH() * Math.max(1, rows.size()) + 4 * dp);
        setMeasuredDimension(w, h);
    }

    @Override protected void onDraw(Canvas c) {
        int best = Integer.MAX_VALUE, leader = -1;
        for (int i = 0; i < rows.size(); i++) {
            RoundResult.Row row = rows.get(i);
            int rem = row.finished ? 0 : row.cardsRemaining;
            if (rem < best) { best = rem; leader = i; }
        }
        float w = getWidth();
        for (int i = 0; i < rows.size(); i++) {
            RoundResult.Row row = rows.get(i);
            float top = i * rowH() + 2 * dp;
            float cy = top + rowH() / 2f;
            int color = Palette.AVATARS[i % Palette.AVATARS.length];

            // avatar
            p.setStyle(Paint.Style.FILL);
            p.setColor(Palette.SURFACE_2);
            c.drawCircle(20 * dp, cy, 14 * dp, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * dp); p.setColor(color);
            c.drawCircle(20 * dp, cy, 14 * dp, p);
            p.setStyle(Paint.Style.FILL);
            text(c, row.name.substring(0, 1).toUpperCase(), 20 * dp, cy, 14 * dp, Palette.TEXT, true, Paint.Align.CENTER);

            // nom + tag IA
            float nameX = 44 * dp;
            text(c, row.name, nameX, cy - 8 * dp, 13 * dp, row.isMe ? Palette.TEAL : Palette.TEXT, true, Paint.Align.LEFT);
            if (row.isBot) {
                float nameW = p.measureText(row.name);
                r.set(nameX + nameW + 6 * dp, cy - 15 * dp, nameX + nameW + 26 * dp, cy - 3 * dp);
                p.setColor(Palette.SURFACE_2); c.drawRoundRect(r, 4 * dp, 4 * dp, p);
                text(c, getContext().getString(R.string.bot_tag_short), r.centerX(), r.centerY(), 9 * dp, Palette.TEXT_DIM, true, Paint.Align.CENTER);
            }
            if (i == leader && best < GameConfig.MAIN_PILE_SIZE) {
                p.setTextSize(13 * dp);
                float after = nameX + p.measureText(row.name) + (row.isBot ? 34 * dp : 8 * dp);
                drawCrown(c, after, cy - 14 * dp, color);
            }

            // cartes restantes
            int rem = row.finished ? 0 : row.cardsRemaining;
            text(c, getResources().getQuantityString(R.plurals.cards_count, rem, rem), w - 8 * dp, cy - 8 * dp, 12 * dp, Palette.TEXT_DIM, false, Paint.Align.RIGHT);

            // barre de progression
            float bx0 = nameX, bx1 = w - 8 * dp, by = cy + 6 * dp, bh = 6 * dp;
            r.set(bx0, by, bx1, by + bh);
            p.setColor(Palette.SURFACE_2); c.drawRoundRect(r, bh / 2, bh / 2, p);
            float progress = row.finished ? 1f : 1f - Math.min(1f, rem / (float) GameConfig.MAIN_PILE_SIZE);
            if (progress > 0) {
                r.set(bx0, by, bx0 + (bx1 - bx0) * progress, by + bh);
                p.setColor(color); c.drawRoundRect(r, bh / 2, bh / 2, p);
            }
        }
    }

    private void drawCrown(Canvas c, float x, float y, int color) {
        float s = 7 * dp;
        crown.reset();
        crown.moveTo(x, y + s); crown.lineTo(x, y); crown.lineTo(x + s * 0.5f, y + s * 0.5f);
        crown.lineTo(x + s, y - s * 0.2f); crown.lineTo(x + s * 1.5f, y + s * 0.5f);
        crown.lineTo(x + s * 2f, y); crown.lineTo(x + s * 2f, y + s); crown.close();
        p.setStyle(Paint.Style.FILL); p.setColor(Palette.GOLD);
        c.drawPath(crown, p);
    }

    private void text(Canvas c, String s, float x, float cy, float size, int color, boolean bold, Paint.Align align) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setTypeface(Fonts.get(getContext(), bold ? "bold" : "regular"));
        c.drawText(s, x, cy - (p.ascent() + p.descent()) / 2f, p);
    }
}
