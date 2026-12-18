package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

/** Publication rapprochée, avec la raison du rapprochement (espèce, genre ou image). */
public final class SimilairePublic {
    public final ObservationPublique observation;
    public final String raison;

    private SimilairePublic(ObservationPublique observation, String raison) {
        this.observation = observation;
        this.raison = raison;
    }

    public static SimilairePublic depuisJson(JSONObject objet) throws JSONException {
        String raison = objet.getString("raison");
        if (!raison.equals("espece") && !raison.equals("genre") && !raison.equals("image"))
            throw new JSONException("Raison de similarité inconnue");
        return new SimilairePublic(ObservationPublique.depuisJson(objet.getJSONObject("observation")), raison);
    }
}
