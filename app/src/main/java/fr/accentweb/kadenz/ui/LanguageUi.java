package fr.accentweb.kadenz.ui;

import android.app.Activity;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.Languages;

import java.util.Locale;

/**
 * Choix de la langue du jeu : 14 langues, chacune affichée dans sa propre langue, plus "langue du système".
 * S'appuie sur les langues par application d'AndroidX : Android 13+ l'enregistre dans les réglages système,
 * les versions précédentes via AppLocalesMetadataHolderService (déclaré dans le manifeste).
 */
public final class LanguageUi {
    private LanguageUi() {}

    /** Étiquette de la langue choisie ("" = suivre le système). */
    public static String currentTag() {
        LocaleListCompat l = AppCompatDelegate.getApplicationLocales();
        return l.isEmpty() || l.get(0) == null ? "" : l.get(0).toLanguageTag();
    }

    public static void apply(String tag) {
        AppCompatDelegate.setApplicationLocales(tag == null || tag.isEmpty()
                ? LocaleListCompat.getEmptyLocaleList() : LocaleListCompat.forLanguageTags(tag));
    }

    /** Nom à afficher pour l'état actuel. */
    public static String currentName(Activity a) {
        Languages.Lang l = Languages.byTag(currentTag());
        return l == null ? a.getString(R.string.language_system) : l.name;
    }

    /**
     * Liste des langues.
     * @param welcome premier lancement : on ne peut pas fermer sans choisir, et la langue la plus proche de celle du téléphone est pré-sélectionnée
     * @param onDone  appelé après le choix (la langue est alors déjà appliquée)
     */
    public static void showDialog(final Activity a, final boolean welcome, final Runnable onDone) {
        int n = Languages.ALL.size();
        CharSequence[] labels = new CharSequence[n + 1];
        labels[0] = a.getString(R.string.language_system);
        for (int i = 0; i < n; i++) labels[i + 1] = Languages.ALL.get(i).name;

        int selected = 0;
        String tag = welcome ? Languages.nearest(Locale.getDefault().toLanguageTag()) : currentTag();
        for (int i = 0; i < n; i++) if (Languages.ALL.get(i).tag.equalsIgnoreCase(tag)) selected = i + 1;

        KDialog.Builder b = KDialog.with(a)
                .title(welcome ? R.string.language_welcome_title : R.string.language_title)
                .items(labels, null, selected, index -> {
                    Prefs.setLanguageChosen(a);                       // avant apply() : l'activité est recréée juste après
                    apply(index == 0 ? "" : Languages.ALL.get(index - 1).tag);
                    if (onDone != null) onDone.run();
                })
                .cancelable(!welcome);
        if (welcome) b.message(R.string.language_welcome_message); else b.negative(R.string.cancel, null);
        b.show();
    }
}
