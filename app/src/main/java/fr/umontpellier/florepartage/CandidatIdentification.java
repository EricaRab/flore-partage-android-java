package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

/** Candidat d'identification renvoyé par le serveur. */
public final class CandidatIdentification {
    public final String nomScientifique, nomCommun, famille, genre, identifiantGbif;
    public final double score;

    private CandidatIdentification(String nomScientifique, String nomCommun, String famille,
                                   String genre, double score, String identifiantGbif) {
        this.nomScientifique = nomScientifique; this.nomCommun = nomCommun;
        this.famille = famille; this.genre = genre; this.score = score;
        this.identifiantGbif = identifiantGbif;
    }

    public static CandidatIdentification depuisJson(JSONObject objet) throws JSONException {
        String nom = objet.getString("nomScientifique");
        if (nom.trim().isEmpty() || nom.length() > 200) throw new JSONException("Candidat mal formé");
        double score = objet.getDouble("score");
        if (score < 0 || score > 1) throw new JSONException("Score invalide");
        return new CandidatIdentification(nom,
                objet.isNull("nomCommun") ? "" : objet.optString("nomCommun", ""),
                objet.isNull("famille") ? "" : objet.optString("famille", ""),
                objet.isNull("genre") ? "" : objet.optString("genre", ""),
                score,
                objet.isNull("identifiantGbif") ? "" : objet.optString("identifiantGbif", ""));
    }
}
