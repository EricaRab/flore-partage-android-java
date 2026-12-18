package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

/** Repère public réduit, utilisé uniquement par la carte. */
public final class PointCarte {
    public final String id, nom, lieu, auteur;
    public final double latitude, longitude;
    public final boolean approximatif;
    private PointCarte(String id, String nom, String lieu, String auteur, double latitude, double longitude, boolean approximatif) {
        this.id = id; this.nom = nom; this.lieu = lieu; this.auteur = auteur;
        this.latitude = latitude; this.longitude = longitude; this.approximatif = approximatif;
    }
    public static PointCarte depuisJson(JSONObject json) throws JSONException {
        return new PointCarte(json.getString("id"), json.getString("nomPlante"), json.getString("lieu"),
                json.getString("auteurPseudo"), json.getDouble("latitude"), json.getDouble("longitude"), json.getBoolean("lieuApproximatif"));
    }
}
