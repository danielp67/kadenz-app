package fr.accentweb.kadenz.online;

import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.Map;

/**
 * Transforme une exception en CLÉ d'erreur (voir ErrorKeys) que l'interface traduit dans la langue du joueur.
 * Le serveur joint la clé à chaque erreur métier (details.key) ; les autres cas sont déduits du code technique.
 */
final class OnlineErrors {
    private OnlineErrors() {}

    static String code(Exception e) {
        return e instanceof FirebaseFunctionsException ? ((FirebaseFunctionsException) e).getCode().name() : "UNKNOWN";
    }

    static String message(Exception e) {
        if (e instanceof FirebaseFunctionsException) {
            FirebaseFunctionsException fe = (FirebaseFunctionsException) e;
            Object details = fe.getDetails();
            if (details instanceof Map) {
                Object key = ((Map<?, ?>) details).get("key");
                if (key instanceof String && !((String) key).isEmpty()) return ErrorKeys.of((String) key);
            }
            switch (fe.getCode()) {
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED: return ErrorKeys.CONNECTION_FAILED;
                case UNAUTHENTICATED:   return ErrorKeys.AUTH_FAILED;
                case INTERNAL:
                case UNKNOWN:           return ErrorKeys.SERVER_ERROR;
                default:                return ErrorKeys.GENERIC;
            }
        }
        return ErrorKeys.CONNECTION_FAILED;
    }
}
