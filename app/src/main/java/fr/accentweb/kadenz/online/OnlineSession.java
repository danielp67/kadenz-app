package fr.accentweb.kadenz.online;

import android.content.Context;

import com.google.firebase.auth.FirebaseUser;

import java.util.Map;

/** Connexion anonyme + profil : la première chose à faire avant tout mode en ligne. */
public final class OnlineSession {

    public interface Callback {
        void onReady(String uid, Profile profile);
        void onError(String message);
    }

    private OnlineSession() {}

    public static final String NOT_CONFIGURED =
            "Le mode en ligne n'est pas encore configuré : ajoutez le fichier google-services.json (voir le README).";

    /** @param nameOrNull pseudo à enregistrer (null = garder celui du serveur, ou en créer un par défaut) */
    public static void ensure(Context context, final String nameOrNull, final Callback cb) {
        if (!Firebases.isConfigured(context)) { cb.onError(NOT_CONFIGURED); return; }
        FirebaseUser user = Firebases.auth().getCurrentUser();
        if (user != null) { loadProfile(nameOrNull, cb); return; }
        Firebases.auth().signInAnonymously()
                .addOnSuccessListener(r -> loadProfile(nameOrNull, cb))
                .addOnFailureListener(e -> cb.onError("Connexion impossible. Vérifiez votre réseau et réessayez."));
    }

    private static void loadProfile(String nameOrNull, final Callback cb) {
        OnlineApi.ensureProfile(nameOrNull, new OnlineApi.Callback<Map<String, Object>>() {
            @Override public void onSuccess(Map<String, Object> v) {
                FirebaseUser u = Firebases.auth().getCurrentUser();
                cb.onReady(u == null ? "" : u.getUid(), Profile.fromMap(v));
            }
            @Override public void onError(String message, String code) { cb.onError(message); }
        });
    }

    public static String uid() {
        FirebaseUser u = Firebases.auth().getCurrentUser();
        return u == null ? null : u.getUid();
    }
}
