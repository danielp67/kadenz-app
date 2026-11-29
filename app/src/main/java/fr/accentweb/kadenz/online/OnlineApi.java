package fr.accentweb.kadenz.online;

import java.util.HashMap;
import java.util.Map;

/**
 * Appels aux fonctions du serveur (kadenz-back). Chaque méthode répond sur le thread principal.
 * Les noms et paramètres correspondent exactement à kadenz-back/functions/index.js.
 */
public final class OnlineApi {

    public interface Callback<T> {
        void onSuccess(T value);
        void onError(String message, String code);
    }

    private OnlineApi() {}

    @SuppressWarnings("unchecked")
    private static void call(String name, Map<String, Object> data, final Callback<Map<String, Object>> cb) {
        Firebases.functions().getHttpsCallable(name).call(data)
                .addOnSuccessListener(result -> {
                    Object d = result.getData();
                    cb.onSuccess(d instanceof Map ? (Map<String, Object>) d : new HashMap<String, Object>());
                })
                .addOnFailureListener(e -> cb.onError(OnlineErrors.message(e), OnlineErrors.code(e)));
    }

    private static Map<String, Object> data(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static Callback<Map<String, Object>> ignoring(final Callback<Boolean> cb) {
        return new Callback<Map<String, Object>>() {
            @Override public void onSuccess(Map<String, Object> v) { if (cb != null) cb.onSuccess(true); }
            @Override public void onError(String m, String c) { if (cb != null) cb.onError(m, c); }
        };
    }

    public static void ensureProfile(String nameOrNull, Callback<Map<String, Object>> cb) {
        call("ensureProfile", nameOrNull == null ? data() : data("name", nameOrNull), cb);
    }

    public static void getOnlineQuota(Callback<Map<String, Object>> cb) {
        call("getOnlineQuota", data(), cb);
    }

    public static void getUpdateInfo(int versionCode, Callback<Map<String, Object>> cb) {
        call("getUpdateInfo", data("versionCode", versionCode), cb);
    }
    public static void createRoom(Callback<Map<String, Object>> cb) { call("createRoom", data(), cb); }

    public static void joinRoom(String code, Callback<Map<String, Object>> cb) { call("joinRoom", data("code", code), cb); }

    public static void leaveRoom(String code, Callback<Boolean> cb) { call("leaveRoom", data("code", code), ignoring(cb)); }

    public static void setReady(String code, boolean ready, Callback<Boolean> cb) {
        call("setReady", data("code", code, "ready", ready), ignoring(cb));
    }

    public static void startGame(String code, Callback<Map<String, Object>> cb) { call("startGame", data("code", code), cb); }

    public static void quickMatch(Callback<Map<String, Object>> cb) { call("quickMatch", data(), cb); }

    public static void cancelQuickMatch(Callback<Boolean> cb) { call("cancelQuickMatch", data(), ignoring(cb)); }

    public static void sendAttack(String code, String to, Callback<Boolean> cb) {
        call("sendAttack", data("code", code, "to", to), ignoring(cb));
    }

    public static void reportFinish(String code, long finishedAtMs, int actions, String log, int malus, Callback<Boolean> cb) {
        call("reportFinish", data("code", code, "finishedAtMs", finishedAtMs, "actions", actions, "log", log, "malus", malus), ignoring(cb));
    }

    /** Supprime le compte et toutes les données du joueur côté serveur (profil, classements, file d'attente, compte d'authentification). */
    public static void deleteAccount(Callback<Boolean> cb) { call("deleteAccount", data(), ignoring(cb)); }

    public static void finalizeRound(String code, Callback<Boolean> cb) { call("finalizeRound", data("code", code), ignoring(cb)); }
}
