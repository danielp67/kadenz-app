package fr.accentweb.kadenz.online;

import java.util.Locale;

/**
 * Les erreurs du serveur arrivent sous forme de CLÉ stable (ex. ROOM_NOT_FOUND). L'interface la traduit dans la langue
 * du joueur avec la chaîne "err_room_not_found". Un message déjà lisible (cas inconnu) est affiché tel quel.
 */
public final class ErrorKeys {
    public static final String PREFIX = "key:";
    public static final String NOT_CONFIGURED = PREFIX + "NOT_CONFIGURED";
    public static final String CONNECTION_FAILED = PREFIX + "CONNECTION_FAILED";
    public static final String SERVER_ERROR = PREFIX + "SERVER_ERROR";
    public static final String AUTH_FAILED = PREFIX + "AUTH_FAILED";
    public static final String GENERIC = PREFIX + "GENERIC";

    private ErrorKeys() {}

    public static String of(String key) { return PREFIX + key; }

    public static boolean isKey(String message) { return message != null && message.startsWith(PREFIX); }

    /** Nom de la ressource texte : "key:ROOM_NOT_FOUND" -> "err_room_not_found". Null si ce n'est pas une clé. */
    public static String resourceName(String message) {
        return isKey(message) ? "err_" + message.substring(PREFIX.length()).toLowerCase(Locale.ROOT) : null;
    }
}
