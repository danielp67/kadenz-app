package fr.accentweb.kadenz.ui;

import android.app.Activity;
import android.content.Context;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import fr.accentweb.kadenz.R;

/** Petits utilitaires d'interface. */
public final class Ui {
    private Ui() {}

    public interface NameCallback { void onName(String name); }

    public static void toast(Context c, String message) { Toast.makeText(c, message, Toast.LENGTH_SHORT).show(); }

    /** Même règle que le serveur : 2 à 16 caractères (lettres, chiffres, espace, _ . -). */
    public static boolean validName(String n) {
        return n != null && n.length() >= 2 && n.length() <= 16 && n.matches("[\\p{L}\\p{N} _.\\-]+");
    }

    public static String cleanName(String raw) { return raw == null ? "" : raw.trim().replaceAll("\\s+", " "); }

    /** Demande un pseudo. Le callback n'est appelé que pour un pseudo valide. */
    public static void promptName(final Activity activity, String current, final NameCallback callback) {
        final EditText input = new EditText(activity);
        input.setSingleLine();
        input.setText(current);
        input.setSelection(input.getText().length());
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        input.setTextColor(Palette.TEXT);
        input.setHintTextColor(Palette.TEXT_DIM);
        input.setHint(R.string.name_hint);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new AlertDialog.Builder(activity)
                .setTitle(R.string.name_title)
                .setMessage(R.string.name_message)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String n = cleanName(input.getText().toString());
                    if (validName(n)) callback.onName(n);
                    else toast(activity, activity.getString(R.string.name_invalid));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
