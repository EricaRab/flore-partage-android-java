package fr.umontpellier.florepartage;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

/** Identifiant privé de cette installation, sans compte, et souvenir local du « J'aime ». */
public final class AppareilLocal {
    private static final String PREFERENCES = "appareil_local";
    private static final String CLE_APPAREIL = "identifiant";
    private static final String PREFIXE_AIME = "aime_";

    private AppareilLocal() { }

    public static String identifiant(Context contexte) {
        SharedPreferences preferences = contexte.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        String identifiant = preferences.getString(CLE_APPAREIL, "");
        try {
            if (!UUID.fromString(identifiant).toString().equals(identifiant)) throw new IllegalArgumentException();
            return identifiant;
        } catch (IllegalArgumentException erreur) {
            identifiant = UUID.randomUUID().toString();
            preferences.edit().putString(CLE_APPAREIL, identifiant).apply();
            return identifiant;
        }
    }

    public static boolean aime(Context contexte, String publication) {
        return contexte.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getBoolean(PREFIXE_AIME + publication, false);
    }

    public static void definirAime(Context contexte, String publication, boolean aime) {
        contexte.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                .putBoolean(PREFIXE_AIME + publication, aime).apply();
    }
}
