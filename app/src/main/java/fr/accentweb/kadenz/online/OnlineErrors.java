package fr.accentweb.kadenz.online;

import com.google.firebase.functions.FirebaseFunctionsException;

/** Messages d'erreur lisibles par le joueur. Les messages métier du serveur ("Code introuvable"...) sont conservés tels quels. */
final class OnlineErrors {
    private OnlineErrors() {}

    static String code(Exception e) {
        return e instanceof FirebaseFunctionsException ? ((FirebaseFunctionsException) e).getCode().name() : "UNKNOWN";
    }

    static String message(Exception e) {
        if (e instanceof FirebaseFunctionsException) {
            switch (((FirebaseFunctionsException) e).getCode()) {
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return "Connexion impossible. Vérifiez votre réseau et réessayez.";
                case UNAUTHENTICATED:
                    return "Connexion au serveur impossible. Réessayez.";
                case INTERNAL:
                case UNKNOWN:
                    return "Erreur du serveur. Réessayez dans un instant.";
                default:
                    String m = e.getMessage();
                    return m != null && !m.isEmpty() ? m : "Une erreur est survenue.";
            }
        }
        return "Connexion impossible. Vérifiez votre réseau et réessayez.";
    }
}
