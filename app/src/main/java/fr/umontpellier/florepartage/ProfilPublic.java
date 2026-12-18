package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Fiche publique d'un membre : compteurs du réseau et état du suivi pour le
 * compte connecté.
 */
public final class ProfilPublic {
    private final String id, pseudo;
    private final long abonnes, abonnements, observations;
    private final boolean suivi, moi;

    public ProfilPublic(String id, String pseudo, long abonnes, long abonnements,
                        long observations, boolean suivi, boolean moi) {
        this.id = id;
        this.pseudo = pseudo;
        this.abonnes = abonnes;
        this.abonnements = abonnements;
        this.observations = observations;
        this.suivi = suivi;
        this.moi = moi;
    }

    public String getId() { return id; }
    public String getPseudo() { return pseudo; }
    public long getAbonnes() { return abonnes; }
    public long getAbonnements() { return abonnements; }
    public long getObservations() { return observations; }
    public boolean estSuivi() { return suivi; }
    public boolean estMoi() { return moi; }

    public static ProfilPublic depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id");
        try {
            if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException erreur) {
            throw new JSONException("Profil invalide");
        }
        return new ProfilPublic(id, objet.getString("pseudo"),
                objet.optLong("abonnes", 0), objet.optLong("abonnements", 0),
                objet.optLong("observations", 0), objet.optBoolean("suivi", false),
                objet.optBoolean("moi", false));
    }
}
