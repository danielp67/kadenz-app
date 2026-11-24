package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import fr.accentweb.kadenz.engine.Card;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.engine.Suit;

import java.util.List;

/**
 * Plateau personnel dessiné au Canvas : Pile Principale, Stock, Défausse, 4 Fondations (privées), Tableau.
 *
 * Interaction (pensée pour jouer vite, d'un pouce) :
 *  - toucher une carte qui peut monter en Fondation => elle y monte tout de suite ;
 *  - sinon la carte est sélectionnée et les cibles légales s'éclairent en teal ;
 *  - toucher une cible pose la carte ; retoucher la carte sélectionnée la place sur le Tableau ;
 *  - toucher le Stock pioche.
 * Un coup refusé fait clignoter la cible en corail (aucune pénalité, section 51.3).
 */
public class BoardView extends View {

    public interface Listener {
        void onDrawStock();
        boolean onMove(Move move);
    }

    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private GameEngine engine;
    private Listener listener;
    private boolean inputEnabled;

    private final RectF mainR = new RectF(), stockR = new RectF(), wasteR = new RectF();
    private final RectF[] foundR = new RectF[Suit.values().length];
    private final RectF[] colR = new RectF[GameConfig.TABLEAU_COLUMNS];
    private final RectF tmp = new RectF();
    private float colW, cardH;

    private Move.Source selSource;          // null = aucune sélection
    private int selIndex = -1;
    private final RectF flashRect = new RectF();
    private long flashUntil;

    // Guide du tutoriel : met en évidence (en pulsant) le coup attendu
    private Move guideMove;
    private boolean guideDraw;

    public BoardView(Context c) { this(c, null); }

    public BoardView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < foundR.length; i++) foundR[i] = new RectF();
        for (int i = 0; i < colR.length; i++) colR[i] = new RectF();
    }

    public void setEngine(GameEngine e) { engine = e; clearSelection(); invalidate(); }
    public void setListener(Listener l) { listener = l; }
    /** Tutoriel : surligne la carte à jouer et sa destination (ou le Stock si drawStock). Passer (null, false) pour éteindre. */
    public void setGuide(Move expected, boolean drawStock) { guideMove = expected; guideDraw = drawStock; invalidate(); }

    public void setInputEnabled(boolean enabled) { inputEnabled = enabled; if (!enabled) clearSelection(); invalidate(); }

    // ------------------------------------------------------------------ mise en page

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float m = 12 * dp, g = 8 * dp;
        float pileW = Math.min(70 * dp, (w * 0.58f - m - 2 * g) / 3f);
        float pileH = pileW * 1.4f;
        mainR.set(m, m, m + pileW, m + pileH);
        stockR.set(mainR); stockR.offset(pileW + g, 0);
        wasteR.set(stockR); wasteR.offset(pileW + g, 0);

        float fx0 = wasteR.right + 2 * g, fx1 = w - m;
        float fw = (fx1 - fx0 - g) / 2f, fh = (pileH - g) / 2f;
        foundR[0].set(fx0, m, fx0 + fw, m + fh);
        foundR[1].set(fx0 + fw + g, m, fx1, m + fh);
        foundR[2].set(fx0, m + fh + g, fx0 + fw, m + pileH);
        foundR[3].set(fx0 + fw + g, m + fh + g, fx1, m + pileH);

        float y0 = m + pileH + 3 * g;
        colW = (w - 2 * m - 3 * g) / 4f;
        cardH = Math.min(colW * 1.35f, 118 * dp);
        for (int i = 0; i < colR.length; i++) {
            float x = m + i * (colW + g);
            colR[i].set(x, y0, x + colW, h - m);
        }
    }

    /** Rectangle de la carte n°idx (sur n) dans une colonne du Tableau. */
    private RectF cardRect(int col, int idx, int n) {
        RectF col0 = colR[col];
        float avail = col0.height() - cardH;
        float step = n > 1 ? Math.min(cardH * 0.30f, avail / (n - 1)) : 0f;
        float top = col0.top + idx * step;
        tmp.set(col0.left, top, col0.right, top + cardH);
        return tmp;
    }

    private RectF topCardRectCopy(int col) {
        int n = engine.tableauColumn(col).size();
        return new RectF(cardRect(col, Math.max(0, n - 1), Math.max(1, n)));
    }

    // ------------------------------------------------------------------ dessin

    @Override protected void onDraw(Canvas c) {
        if (engine == null) return;
        if (selSource != null && engine.peek(selSource, selIndex) == null) clearSelection();

        drawPiles(c);
        drawFoundations(c);
        drawTableau(c);
        drawHints(c);

        if (SystemClock.uptimeMillis() < flashUntil) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * dp); p.setColor(Palette.CORAL);
            c.drawRoundRect(flashRect, 8 * dp, 8 * dp, p);
        }

        if (guideMove != null || guideDraw) {
            drawGuide(c);
            postInvalidateOnAnimation();       // anime la pulsation
        }
    }

    private void drawGuide(Canvas c) {
        float pulse = (float) (0.5 + 0.5 * Math.sin(SystemClock.uptimeMillis() / 220.0));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((3f + 1.5f * pulse) * dp);
        p.setColor((Palette.GOLD & 0x00FFFFFF) | ((int) (110 + 145 * pulse) << 24));
        if (guideDraw) c.drawRoundRect(stockR, 8 * dp, 8 * dp, p);
        if (guideMove != null) {
            RectF src = sourceRect(guideMove.source, guideMove.sourceIndex);
            RectF dst = targetRect(guideMove);
            if (src != null) c.drawRoundRect(src, 8 * dp, 8 * dp, p);
            if (dst != null) c.drawRoundRect(dst, 8 * dp, 8 * dp, p);
        }
    }

    private RectF sourceRect(Move.Source s, int idx) {
        switch (s) {
            case MAIN:  return new RectF(mainR);
            case WASTE: return new RectF(wasteR);
            default:    return engine.tableauColumn(idx).isEmpty() ? null : topCardRectCopy(idx);
        }
    }

    private RectF targetRect(Move m) {
        if (m.target == Move.Target.FOUNDATION) return new RectF(foundR[m.targetIndex]);
        return engine.tableauColumn(m.targetIndex).isEmpty()
                ? new RectF(colR[m.targetIndex].left, colR[m.targetIndex].top, colR[m.targetIndex].right, colR[m.targetIndex].top + cardH)
                : topCardRectCopy(m.targetIndex);
    }

    private void drawPiles(Canvas c) {
        // Pile Principale : effet de pile + carte du dessus + compteur
        int n = engine.cardsRemaining();
        for (int k = Math.min(2, n - 1); k >= 1; k--) {
            tmp.set(mainR); tmp.offset(k * 3 * dp, k * 3 * dp);
            fill(c, tmp, Palette.SURFACE_2, Palette.STROKE);
        }
        Card top = engine.peek(Move.Source.MAIN, -1);
        if (top != null) drawCard(c, mainR, top, true);
        else outline(c, mainR);
        if (n > 0) badge(c, String.valueOf(n), mainR.centerX(), mainR.bottom - 2 * dp);

        // Stock
        if (engine.stockSize() > 0) {
            fill(c, stockR, Palette.SURFACE_2, Palette.TEAL);
            text(c, "K", stockR.centerX(), stockR.centerY(), stockR.width() * 0.45f, Palette.TEAL, true, Paint.Align.CENTER);
            badge(c, String.valueOf(engine.stockSize()), stockR.centerX(), stockR.bottom - 2 * dp);
        } else {
            outline(c, stockR);
            if (engine.wasteSize() > 0) {   // stock vide : toucher recycle la défausse
                text(c, "\u21BB", stockR.centerX(), stockR.centerY(), stockR.width() * 0.5f, Palette.TEXT_DIM, true, Paint.Align.CENTER);
            }
        }

        // Défausse
        Card w = engine.peek(Move.Source.WASTE, -1);
        if (w != null) drawCard(c, wasteR, w, true); else outline(c, wasteR);

        if (selSource == Move.Source.MAIN) highlight(c, mainR, Palette.TEXT);
        if (selSource == Move.Source.WASTE) highlight(c, wasteR, Palette.TEXT);
    }

    private void drawFoundations(Canvas c) {
        for (Suit s : Suit.values()) {
            RectF r = foundR[s.ordinal()];
            int top = engine.foundationTop(s.ordinal());
            int color = Palette.suitColor(s);
            boolean complete = top >= GameConfig.MAX_VALUE;
            fill(c, r, complete ? color : Palette.SURFACE, color);
            drawShape(c, s, r.left + r.height() * 0.5f, r.centerY(), r.height() * 0.22f, complete ? Palette.onSuit(s) : color);
            text(c, top == 0 ? "\u2013" : String.valueOf(top), r.right - r.width() * 0.32f, r.centerY(),
                    r.height() * 0.5f, complete ? Palette.onSuit(s) : Palette.TEXT, true, Paint.Align.CENTER);
        }
    }

    private void drawTableau(Canvas c) {
        for (int col = 0; col < colR.length; col++) {
            List<Card> cards = engine.tableauColumn(col);
            if (cards.isEmpty()) { outline(c, colR[col].left, colR[col].top, colR[col].right, colR[col].top + cardH); continue; }
            for (int i = 0; i < cards.size(); i++) {
                boolean isTop = i == cards.size() - 1;
                RectF r = cardRect(col, i, cards.size());
                drawCard(c, r, cards.get(i), isTop);
                if (isTop && selSource == Move.Source.TABLEAU && selIndex == col) highlight(c, r, Palette.TEXT);
            }
        }
    }

    /** Éclaire les cibles légales de la carte sélectionnée. */
    private void drawHints(Canvas c) {
        if (selSource == null) return;
        for (int i = 0; i < foundR.length; i++) {
            if (engine.canApply(Move.toFoundation(selSource, selIndex, i))) highlight(c, foundR[i], Palette.TEAL);
        }
        for (int col = 0; col < colR.length; col++) {
            if (engine.canApply(Move.toTableau(selSource, selIndex, col))) {
                if (engine.tableauColumn(col).isEmpty()) {
                    tmp.set(colR[col].left, colR[col].top, colR[col].right, colR[col].top + cardH);
                    highlight(c, tmp, Palette.TEAL);
                } else {
                    highlight(c, topCardRectCopy(col), Palette.TEAL);
                }
            }
        }
    }

    // ------------------------------------------------------------------ primitives

    private void drawCard(Canvas c, RectF r, Card card, boolean full) {
        float rad = 8 * dp;
        p.setStyle(Paint.Style.FILL); p.setColor(Palette.suitColor(card.suit));
        c.drawRoundRect(r, rad, rad, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * dp); p.setColor(0x55000000);
        c.drawRoundRect(r, rad, rad, p);

        int fg = Palette.onSuit(card.suit);
        float corner = r.width() * 0.27f;
        text(c, String.valueOf(card.value), r.left + r.width() * 0.10f, r.top + corner * 0.75f, corner, fg, true, Paint.Align.LEFT);
        drawShape(c, card.suit, r.right - r.width() * 0.20f, r.top + corner * 0.75f, r.width() * 0.09f, withAlpha(fg, 0xCC));
        if (full) {
            text(c, String.valueOf(card.value), r.centerX(), r.centerY() + r.height() * 0.06f, r.height() * 0.40f, fg, true, Paint.Align.CENTER);
        }
    }

    private void drawShape(Canvas c, Suit s, float cx, float cy, float rad, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        switch (s) {
            case ONDE:
                c.drawCircle(cx, cy, rad, p); break;
            case FEU:
                path.reset(); path.moveTo(cx, cy - rad); path.lineTo(cx + rad, cy + rad * 0.85f);
                path.lineTo(cx - rad, cy + rad * 0.85f); path.close(); c.drawPath(path, p); break;
            case FOUDRE:
                c.drawRect(cx - rad * 0.85f, cy - rad * 0.85f, cx + rad * 0.85f, cy + rad * 0.85f, p); break;
            default:
                path.reset(); path.moveTo(cx, cy - rad); path.lineTo(cx + rad, cy); path.lineTo(cx, cy + rad);
                path.lineTo(cx - rad, cy); path.close(); c.drawPath(path, p);
        }
    }

    private void fill(Canvas c, RectF r, int fillColor, int strokeColor) {
        p.setStyle(Paint.Style.FILL); p.setColor(fillColor);
        c.drawRoundRect(r, 8 * dp, 8 * dp, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * dp); p.setColor(strokeColor);
        c.drawRoundRect(r, 8 * dp, 8 * dp, p);
    }

    private void outline(Canvas c, RectF r) { outline(c, r.left, r.top, r.right, r.bottom); }

    private void outline(Canvas c, float l, float t, float r, float b) {
        tmp.set(l, t, r, b);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * dp); p.setColor(Palette.STROKE);
        c.drawRoundRect(tmp, 8 * dp, 8 * dp, p);
    }

    private void highlight(Canvas c, RectF r, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * dp); p.setColor(color);
        c.drawRoundRect(r, 8 * dp, 8 * dp, p);
    }

    private void badge(Canvas c, String s, float cx, float bottom) {
        p.setTextSize(11 * dp);
        float w = p.measureText(s) + 12 * dp, h = 16 * dp;
        tmp.set(cx - w / 2f, bottom - h, cx + w / 2f, bottom);
        p.setStyle(Paint.Style.FILL); p.setColor(Palette.BG);
        c.drawRoundRect(tmp, h / 2f, h / 2f, p);
        text(c, s, cx, tmp.centerY(), 11 * dp, Palette.TEXT, true, Paint.Align.CENTER);
    }

    private void text(Canvas c, String s, float x, float cy, float size, int color, boolean bold, Paint.Align align) {
        p.setStyle(Paint.Style.FILL); p.setColor(color); p.setTextSize(size); p.setTextAlign(align);
        p.setTypeface(Fonts.get(getContext(), bold ? "bold" : "regular"));
        c.drawText(s, x, cy - (p.ascent() + p.descent()) / 2f, p);
    }

    private static int withAlpha(int color, int alpha) { return (color & 0x00FFFFFF) | (alpha << 24); }

    // ------------------------------------------------------------------ interaction

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (engine == null || !inputEnabled) return super.onTouchEvent(e);
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) { handleTap(e.getX(), e.getY()); performClick(); return true; }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    private void handleTap(float x, float y) {
        if (stockR.contains(x, y)) { clearSelection(); listener.onDrawStock(); invalidate(); return; }
        for (int i = 0; i < foundR.length; i++) {
            if (foundR[i].contains(x, y)) {
                if (selSource != null) attempt(Move.toFoundation(selSource, selIndex, i), foundR[i]);
                return;
            }
        }
        if (mainR.contains(x, y)) { sourceTap(Move.Source.MAIN, -1, mainR); return; }
        if (wasteR.contains(x, y)) { sourceTap(Move.Source.WASTE, -1, wasteR); return; }
        for (int col = 0; col < colR.length; col++) {
            if (colR[col].contains(x, y)) { columnTap(col); return; }
        }
        clearSelection(); invalidate();
    }

    private void columnTap(int col) {
        boolean otherSelected = selSource != null && !(selSource == Move.Source.TABLEAU && selIndex == col);
        RectF target = engine.tableauColumn(col).isEmpty()
                ? new RectF(colR[col].left, colR[col].top, colR[col].right, colR[col].top + cardH)
                : topCardRectCopy(col);
        if (otherSelected) { attempt(Move.toTableau(selSource, selIndex, col), target); return; }
        sourceTap(Move.Source.TABLEAU, col, target);
    }

    private void sourceTap(Move.Source s, int idx, RectF rect) {
        Card card = engine.peek(s, idx);
        if (card == null) { clearSelection(); invalidate(); return; }

        if (selSource == s && selIndex == idx) {            // 2e tap : placer sur le Tableau
            Move best = firstTableauMove(s, idx);
            if (best != null) attempt(best, rect); else { flash(rect); clearSelection(); invalidate(); }
            return;
        }
        Move up = Move.toFoundation(s, idx, card.suit.ordinal());
        if (engine.canApply(up)) { attempt(up, rect); return; }   // 1er tap : Fondation directe

        selSource = s; selIndex = idx;
        invalidate();
    }

    private Move firstTableauMove(Move.Source s, int idx) {
        Move emptyOption = null;
        for (int col = 0; col < colR.length; col++) {
            Move m = Move.toTableau(s, idx, col);
            if (!engine.canApply(m)) continue;
            if (!engine.tableauColumn(col).isEmpty()) return m;
            if (emptyOption == null) emptyOption = m;
        }
        return emptyOption;
    }

    private void attempt(Move m, RectF flashOnFail) {
        RectF failRect = new RectF(flashOnFail);
        clearSelection();
        boolean ok = listener.onMove(m);
        if (!ok) flash(failRect);
        invalidate();
    }

    private void flash(RectF r) {
        flashRect.set(r);
        flashUntil = SystemClock.uptimeMillis() + 260;
        postInvalidateDelayed(280);
    }

    private void clearSelection() { selSource = null; selIndex = -1; }
}
