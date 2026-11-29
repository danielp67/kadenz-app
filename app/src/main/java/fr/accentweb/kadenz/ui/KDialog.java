package fr.accentweb.kadenz.ui;

import android.app.Activity;
import android.app.Dialog;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import fr.accentweb.kadenz.R;

/**
 * Boîte de dialogue aux couleurs de la DA (même langage que l'encart du tutoriel) : coins arrondis, bord fin,
 * titre teal, boutons de l'application. Remplace AlertDialog dans toute l'app.
 *
 *   KDialog.with(this).title(R.string.x).message(R.string.y).positive(R.string.ok, () -> ...).negative(R.string.cancel, null).show();
 *   KDialog.with(this).title(...).items(labels, details, selectedIndex, index -> ...).show();       // liste de choix
 */
public final class KDialog {
    private KDialog() {}

    public interface Choice { void onChoice(int index); }
    /** Action d'un bouton : renvoyer false pour garder la boîte ouverte (ex. saisie invalide). */
    public interface Action { boolean run(); }

    public static Builder with(Activity activity) { return new Builder(activity); }

    public static final class Builder {
        private final Activity activity;
        private CharSequence title, message, positiveText, negativeText;
        private View content;
        private CharSequence[] labels, details;
        private int selected = -1;
        private Choice choice;
        private Action positive, negative;
        private boolean danger, cancelable = true;
        private boolean showKeyboard;

        Builder(Activity a) { this.activity = a; }

        public Builder title(int res) { this.title = activity.getString(res); return this; }
        public Builder title(CharSequence t) { this.title = t; return this; }
        public Builder message(int res) { this.message = activity.getString(res); return this; }
        public Builder message(CharSequence m) { this.message = m; return this; }
        public Builder view(View v) { this.content = v; return this; }
        public Builder danger(boolean d) { this.danger = d; return this; }
        public Builder cancelable(boolean c) { this.cancelable = c; return this; }
        public Builder keyboard(boolean k) { this.showKeyboard = k; return this; }

        /** Liste de choix : un appui sur une ligne ferme la boîte et appelle `choice`. `details` et `selected` sont facultatifs. */
        public Builder items(CharSequence[] labels, CharSequence[] details, int selected, Choice choice) {
            this.labels = labels; this.details = details; this.selected = selected; this.choice = choice;
            return this;
        }

        public Builder positive(int res, final Runnable r) {
            return positiveAction(res, () -> { if (r != null) r.run(); return true; });
        }
        public Builder positiveAction(int res, Action a) { this.positiveText = activity.getString(res); this.positive = a; return this; }
        public Builder positiveAction(CharSequence text, Action a) { this.positiveText = text; this.positive = a; return this; }
        public Builder negative(int res, final Runnable r) {
            this.negativeText = activity.getString(res);
            this.negative = () -> { if (r != null) r.run(); return true; };
            return this;
        }

        public Dialog show() {
            final Dialog dialog = new Dialog(activity, R.style.Theme_Kadenz_DialogWindow);
            View root = LayoutInflater.from(activity).inflate(R.layout.dialog_kadenz, null);
            float density = activity.getResources().getDisplayMetrics().density;

            TextView titleView = root.findViewById(R.id.dlgTitle);
            TextView messageView = root.findViewById(R.id.dlgMessage);
            FrameLayout contentView = root.findViewById(R.id.dlgContent);
            ScrollView scroll = root.findViewById(R.id.dlgScroll);
            LinearLayout list = root.findViewById(R.id.dlgList);
            Button negativeButton = root.findViewById(R.id.dlgNegative);
            Button positiveButton = root.findViewById(R.id.dlgPositive);
            View gap = root.findViewById(R.id.dlgGap);

            if (title == null) titleView.setVisibility(View.GONE); else titleView.setText(title);
            if (message == null) messageView.setVisibility(View.GONE); else messageView.setText(message);
            if (content == null) contentView.setVisibility(View.GONE); else contentView.addView(content);

            if (labels == null) {
                scroll.setVisibility(View.GONE);
            } else {
                LayoutInflater inflater = LayoutInflater.from(activity);
                for (int i = 0; i < labels.length; i++) {
                    View row = inflater.inflate(R.layout.item_dialog_choice, list, false);
                    ((TextView) row.findViewById(R.id.tvLabel)).setText(labels[i]);
                    TextView detail = row.findViewById(R.id.tvDetail);
                    if (details != null && details[i] != null) detail.setText(details[i]); else detail.setVisibility(View.GONE);
                    if (i == selected) {
                        row.setBackgroundResource(R.drawable.bg_choice_selected);
                        row.findViewById(R.id.ivCheck).setVisibility(View.VISIBLE);
                    }
                    final int index = i;
                    row.setOnClickListener(v -> { dialog.dismiss(); if (choice != null) choice.onChoice(index); });
                    list.addView(row);
                }
                // Liste longue (ex. 15 langues) : la zone défile au lieu de sortir de l'écran
                DisplayMetrics dm = activity.getResources().getDisplayMetrics();
                int max = (int) (dm.heightPixels * 0.5f);
                if (labels.length * 60 * density > max) scroll.getLayoutParams().height = max;
            }

            // boutons : sans bouton explicite, une boîte d'information reçoit un simple "OK"
            if (positiveText == null && negativeText == null && labels == null) {
                positiveText = activity.getString(R.string.ok);
                positive = () -> true;
            }
            if (positiveText == null) { positiveButton.setVisibility(View.GONE); gap.setVisibility(View.GONE); }
            if (negativeText == null) { negativeButton.setVisibility(View.GONE); gap.setVisibility(View.GONE); }
            if (positiveText == null && negativeText == null) root.findViewById(R.id.dlgButtons).setVisibility(View.GONE);
            if (positiveText != null) {
                positiveButton.setText(positiveText);
                // danger : bouton corail ; confirmation ordinaire : bouton teal
                positiveButton.setBackgroundResource(danger ? R.drawable.bg_btn_primary : R.drawable.bg_btn_teal);
                positiveButton.setTextColor(activity.getResources().getColorStateList(danger ? R.color.btn_text : R.color.btn_text_dark));
                positiveButton.setOnClickListener(v -> { if (positive == null || positive.run()) dialog.dismiss(); });
            }
            if (negativeText != null) {
                negativeButton.setText(negativeText);
                negativeButton.setOnClickListener(v -> { if (negative != null) negative.run(); dialog.dismiss(); });
            }

            Fonts.apply(root);
            dialog.setContentView(root);
            dialog.setCancelable(cancelable);
            dialog.setCanceledOnTouchOutside(cancelable);
            dialog.show();

            Window w = dialog.getWindow();
            if (w != null) {
                int width = (int) Math.min(activity.getResources().getDisplayMetrics().widthPixels * 0.92f, 420 * density);
                w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (showKeyboard) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            }
            return dialog;
        }
    }
}
