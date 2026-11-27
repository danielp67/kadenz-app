package fr.accentweb.kadenz.ui;

import android.app.Activity;
import android.content.Context;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.Toast;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.ErrorKeys;

/** Petits utilitaires d'interface. */
public final class Ui {
    private Ui() {}

    public interface NameCallback { void onName(String name); }

    public static void toast(Context c, String message) { Toast.makeText(c, message, Toast.LENGTH_SHORT).show(); }

    public static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    /**
     * Texte d'une erreur dans la langue du joueur. Le serveur et la couche réseau renvoient une CLÉ ("key:ROOM_NOT_FOUND") :
     * on la traduit avec la chaîne "err_room_not_found". Un texte déjà lisible est affiché tel quel.
     */
    public static String errorText(Context c, String message) {
        String res = ErrorKeys.resourceName(message);
        if (res == null) return message == null || message.isEmpty() ? c.getString(R.string.err_generic) : message;
        int id = c.getResources().getIdentifier(res, "string", c.getPackageName());
        return id != 0 ? c.getString(id) : c.getString(R.string.err_generic);
    }

    /** Même règle que le serveur : 2 à 16 caractères (lettres de toutes écritures, chiffres, espace, _ . -). */
    public static boolean validName(String n) {
        return n != null && n.length() >= 2 && n.length() <= 16 && n.matches("[\\p{L}\\p{M}\\p{N} _.\\-]+");
    }

    public static String cleanName(String raw) { return raw == null ? "" : raw.trim().replaceAll("\\s+", " "); }

    /** Demande un pseudo. Le callback n'est appelé que pour un pseudo valide ; la boîte reste ouverte tant qu'il est invalide. */
    public static void promptName(final Activity activity, String current, final NameCallback callback) {
        final EditText input = new EditText(activity);
        input.setSingleLine();
        input.setText(current);
        input.setSelection(input.getText().length());
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        input.setTextColor(Palette.TEXT);
        input.setHintTextColor(Palette.TEXT_DIM);
        input.setHint(R.string.name_hint);
        input.setBackgroundResource(R.drawable.bg_input);
        int pad = (int) dp(activity, 14);
        input.setPadding(pad, pad, pad, pad);
        input.setTypeface(Fonts.get(activity, "medium"));

        KDialog.with(activity)
                .title(R.string.name_title)
                .message(R.string.name_message)
                .view(input)
                .keyboard(true)
                .positiveAction(R.string.ok, () -> {
                    String n = cleanName(input.getText().toString());
                    if (!validName(n)) { toast(activity, activity.getString(R.string.name_invalid)); return false; }
                    callback.onName(n);
                    return true;
                })
                .negative(R.string.cancel, null)
                .show();
    }
}
