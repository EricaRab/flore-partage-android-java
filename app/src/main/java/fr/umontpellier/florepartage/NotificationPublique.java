package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Notification d'une publication d'un membre suivi. */
public final class NotificationPublique {
    private final String id, type, acteurId, acteurPseudo, observationId, observationNom, observationLieu;
    private final long creeLe;
    private final boolean lue;

    public NotificationPublique(String id, String type, long creeLe, boolean lue,
                                String acteurId, String acteurPseudo,
                                String observationId, String observationNom, String observationLieu) {
        this.id = id;
        this.type = type;
        this.creeLe = creeLe;
        this.lue = lue;
        this.acteurId = acteurId;
        this.acteurPseudo = acteurPseudo;
        this.observationId = observationId;
        this.observationNom = observationNom;
        this.observationLieu = observationLieu;
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public long getCreeLe() { return creeLe; }
    public boolean estLue() { return lue; }
    public String getActeurId() { return acteurId; }
    public String getActeurPseudo() { return acteurPseudo; }
    public String getObservationId() { return observationId; }
    public String getObservationNom() { return observationNom; }
    public String getObservationLieu() { return observationLieu; }

    public static NotificationPublique depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id"), observation = objet.getString("observationId");
        try {
            if (!UUID.fromString(id).toString().equals(id)
                    || !UUID.fromString(observation).toString().equals(observation)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException erreur) {
            throw new JSONException("Notification invalide");
        }
        return new NotificationPublique(id, objet.getString("type"), objet.getLong("creeLe"),
                objet.optBoolean("lue", false), objet.getString("acteurId"),
                objet.getString("acteurPseudo"), observation, objet.getString("observationNom"),
                objet.optString("observationLieu", ""));
    }
}
