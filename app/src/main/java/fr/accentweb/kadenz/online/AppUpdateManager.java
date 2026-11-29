package fr.accentweb.kadenz.online;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import java.util.Map;

import fr.accentweb.kadenz.BuildConfig;
import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.ui.KDialog;

/**
 * Vérifie auprès du serveur (callable getUpdateInfo) si une mise à jour est requise.
 * Le serveur lit appConfig/update_message et compare avec le versionCode envoyé.
 * La popup utilise KDialog pour rester dans la DA de l'application.
 */
public final class AppUpdateManager {

    private static final String TAG = "KadenzUpdate";

    /** Popup actuellement affichée et activité qui la possède. */
    private static Dialog currentDialog;
    private static Activity currentOwner;

    private AppUpdateManager() {}

    public static void check(Activity activity, Runnable onFinished) {

        Log.d(TAG, "check() appelé, versionCode=" + BuildConfig.VERSION_CODE);

        if (activity == null
                || activity.isFinishing()
                || activity.isDestroyed()
                || !Firebases.isConfigured(activity)) {
            Log.w(TAG, "check() ignoré (activité invalide ou Firebase non configuré)");
            finish(onFinished);
            return;
        }

        if (currentDialog != null) {
            if (currentDialog.isShowing() && currentOwner == activity) {
                Log.d(TAG, "check() : popup déjà affichée pour cette activité");
                return; // on bloque le démarrage derrière la popup
            }
            try {
                currentDialog.dismiss();
            } catch (RuntimeException ignored) {
            }
            currentDialog = null;
            currentOwner = null;
        }

        OnlineApi.getUpdateInfo(BuildConfig.VERSION_CODE,
                new OnlineApi.Callback<Map<String, Object>>() {

                    @Override
                    public void onSuccess(Map<String, Object> info) {
                        Log.d(TAG, "getUpdateInfo -> " + info);

                        if (activity.isFinishing() || activity.isDestroyed()) {
                            finish(onFinished);
                            return;
                        }

                        if (!Boolean.TRUE.equals(info.get("required"))) {
                            finish(onFinished);
                            return;
                        }

                        show(activity, info, onFinished);
                    }

                    @Override
                    public void onError(String message, String code) {
                        Log.e(TAG, "getUpdateInfo failed: " + code + " " + message);
                        finish(onFinished);
                    }
                });
    }

    private static void show(
            Activity activity,
            Map<String, Object> info,
            Runnable onFinished
    ) {

        if (currentDialog != null && currentDialog.isShowing() && currentOwner == activity) {
            return; // déjà affichée (deux check() en vol)
        }

        if (activity.isFinishing() || activity.isDestroyed()) {
            finish(onFinished);
            return;
        }

        final boolean mandatory = Boolean.TRUE.equals(info.get("mandatory"));

        String title = str(info, "title",
                activity.getString(R.string.app_update_title));

        String message = str(info, "message",
                activity.getString(R.string.app_update_message));

        String buttonLabel = str(info, "buttonLabel",
                activity.getString(R.string.app_update_button));

        String actionUrl = str(info, "actionUrl",
                "https://play.google.com/store/apps/details?id="
                        + activity.getPackageName());

        final boolean[] openingStore = {false};

        KDialog.Builder builder = KDialog.with(activity)
                .title(title)
                .message(message)
                .cancelable(!mandatory)
                .positiveAction(buttonLabel, () -> {
                    openUpdatePage(activity, actionUrl);

                    if (mandatory) {
                        return false; // la popup reste affichée
                    }

                    openingStore[0] = true;
                    return true; // fermeture
                });

        if (!mandatory) {
            builder.negative(R.string.later, null);
        }

        Dialog dialog = builder.show();

        currentDialog = dialog;
        currentOwner = activity;
        Log.d(TAG, "popup affichée (mandatory=" + mandatory + ")");

        dialog.setOnDismissListener(d -> {
            if (currentDialog == dialog) {
                currentDialog = null;
                currentOwner = null;
            }

            // Si le joueur ouvre le Play Store, on ne poursuit pas
            // le démarrage derrière celui-ci.
            if (openingStore[0]) {
                return;
            }

            // Une mise à jour obligatoire bloque le démarrage.
            if (!mandatory) {
                finish(onFinished);
            }
        });
    }

    private static String str(Map<String, Object> map, String key, String fallback) {
        Object v = map.get(key);
        return (v instanceof String && !((String) v).isEmpty()) ? (String) v : fallback;
    }

    private static void finish(Runnable callback) {
        if (callback != null) {
            callback.run();
        }
    }

    private static void openUpdatePage(Activity activity, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            activity.startActivity(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot Open " + url, e);
        }
    }
}