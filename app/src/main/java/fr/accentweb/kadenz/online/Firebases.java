package fr.accentweb.kadenz.online;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.functions.FirebaseFunctions;

import fr.accentweb.kadenz.BuildConfig;

/**
 * Point d'accès unique à Firebase.
 *  - isConfigured() : faux tant que app/google-services.json est absent => l'app reste utilisable hors ligne ;
 *  - en développement (-PkadenzEmulator=true), tout est redirigé vers l'émulateur Firebase de votre PC.
 */
public final class Firebases {
    public static final String FUNCTIONS_REGION = "europe-west1";   // doit correspondre à kadenz-back/functions/src/config.js
    private static final String EMULATOR_HOST = "10.0.2.2";          // l'émulateur Android voit votre PC sous cette adresse

    private static boolean wired;

    private Firebases() {}

    public static boolean isConfigured(Context context) {
        return !FirebaseApp.getApps(context).isEmpty();
    }

    private static synchronized void wire() {
        if (wired) return;
        wired = true;
        if (BuildConfig.USE_EMULATOR) {
            FirebaseAuth.getInstance().useEmulator(EMULATOR_HOST, 9099);
            FirebaseDatabase.getInstance().useEmulator(EMULATOR_HOST, 9000);
            FirebaseFunctions.getInstance(FUNCTIONS_REGION).useEmulator(EMULATOR_HOST, 5001);
        }
    }

    public static FirebaseAuth auth()         { wire(); return FirebaseAuth.getInstance(); }
    public static FirebaseDatabase database() { wire(); return FirebaseDatabase.getInstance(); }
    public static FirebaseFunctions functions() { wire(); return FirebaseFunctions.getInstance(FUNCTIONS_REGION); }
}
