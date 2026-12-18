package fr.umontpellier.florepartage;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Session privée de cette installation, toujours associée à une adresse de serveur. */
public final class SessionUtilisateur {
    private final String serveur;
    private final String jeton;
    private final long expireLe;
    private final String id;
    private final String pseudo;
    private final String courriel;

    private SessionUtilisateur(String serveur, String jeton, long expireLe,
                               String id, String pseudo, String courriel) {
        this.serveur = serveur;
        this.jeton = jeton;
        this.expireLe = expireLe;
        this.id = id;
        this.pseudo = pseudo;
        this.courriel = courriel;
    }

    public String getJeton() { return jeton; }
    public String getId() { return id; }
    public String getPseudo() { return pseudo; }
    public String getCourriel() { return courriel; }
    public String getServeur() { return serveur; }

    public static SessionUtilisateur depuisReponse(String adresse, JSONObject reponse) throws JSONException {
        String jeton = reponse.getString("jeton");
        long expiration = reponse.getLong("expireLe");
        if (!jeton.matches("[A-Za-z0-9_-]{43}") || expiration <= 0) {
            throw new JSONException("Session mal formée");
        }
        JSONObject compte = reponse.getJSONObject("compte");
        return creer(adresse, jeton, expiration, compte);
    }

    public SessionUtilisateur actualiserProfil(JSONObject compte) throws JSONException {
        SessionUtilisateur resultat = creer(serveur, jeton, expireLe, compte);
        if (!id.equals(resultat.id)) throw new JSONException("Compte inattendu");
        return resultat;
    }

    private static SessionUtilisateur creer(String adresse, String jeton, long expiration,
                                            JSONObject compte) throws JSONException {
        String id = compte.getString("id");
        try { UUID.fromString(id); }
        catch (IllegalArgumentException erreur) { throw new JSONException("Compte mal formé"); }
        String pseudo = compte.getString("pseudo");
        String courriel = compte.getString("courriel");
        if (pseudo.isEmpty() || pseudo.length() > 50 || courriel.isEmpty() || courriel.length() > 254) {
            throw new JSONException("Profil mal formé");
        }
        return new SessionUtilisateur(adresse, jeton, expiration, id, pseudo, courriel);
    }

    public void enregistrer(Context contexte) {
        contexte.getSharedPreferences("session", Context.MODE_PRIVATE).edit().clear()
                .putString("serveur", serveur).putString("jeton", jeton).putLong("expireLe", expireLe)
                .putString("id", id).putString("pseudo", pseudo).putString("courriel", courriel).apply();
    }

    public static SessionUtilisateur lire(Context contexte) {
        SharedPreferences preferences = contexte.getSharedPreferences("session", Context.MODE_PRIVATE);
        String serveur = preferences.getString("serveur", "");
        if (!serveur.equals(ConfigurationServeur.lireAdresse(contexte))) return null;
        String jeton = preferences.getString("jeton", "");
        long expiration = preferences.getLong("expireLe", 0);
        if (!jeton.matches("[A-Za-z0-9_-]{43}") || expiration <= System.currentTimeMillis()) {
            effacer(contexte);
            return null;
        }
        return new SessionUtilisateur(serveur, jeton, expiration, preferences.getString("id", ""),
                preferences.getString("pseudo", ""), preferences.getString("courriel", ""));
    }

    public static void effacer(Context contexte) {
        contexte.getSharedPreferences("session", Context.MODE_PRIVATE).edit().clear().apply();
    }
}
