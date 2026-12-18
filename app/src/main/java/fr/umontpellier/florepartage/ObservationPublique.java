package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Instantané d'une publication tel que le serveur le renvoie : auteur, informations, espèce, audio, groupe et visibilité.
 */
public final class ObservationPublique {
    private final String id, auteurId, auteurPseudo, visibilite;
    private final long publieeLe;
    private final InformationsObservation informations;
    private final EspeceDeclaree espece;
    private final boolean audio;
    private final GroupeResume groupe;

    private ObservationPublique(String id, String auteurId, String auteurPseudo, long publieeLe,
                                InformationsObservation informations, EspeceDeclaree espece, boolean audio,
                                GroupeResume groupe, String visibilite) {
        this.id = id; this.auteurId = auteurId; this.auteurPseudo = auteurPseudo;
        this.publieeLe = publieeLe; this.informations = informations;
        this.espece = espece; this.audio = audio; this.groupe = groupe;
        this.visibilite = visibilite;
    }
    public String getId() { return id; }
    public String getAuteurId() { return auteurId; }
    public String getAuteurPseudo() { return auteurPseudo; }
    public long getPublieeLe() { return publieeLe; }
    public InformationsObservation getInformations() { return informations; }
    public EspeceDeclaree getEspece() { return espece; }
    public boolean aAudio() { return audio; }
    public GroupeResume getGroupe() { return groupe; }
    public String getVisibilite() { return visibilite; }
    public boolean estBrouillon() { return "private".equals(visibilite); }
    public ObservationPublique avecEspece(EspeceDeclaree choix) {
        return new ObservationPublique(id, auteurId, auteurPseudo, publieeLe, informations, choix, audio, groupe, visibilite);
    }

    public static ObservationPublique depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id"), auteur = objet.getString("auteurId");
        try {
            if (!UUID.fromString(id).toString().equals(id) || !UUID.fromString(auteur).toString().equals(auteur)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException erreur) { throw new JSONException("Identifiant public invalide"); }
        JSONObject infos = objet.getJSONObject("informations");
        InformationsObservation informations = new InformationsObservation(infos.getString("nomPlante"), infos.getString("lieu"),
                infos.getString("description"), infos.getString("dateDebut"), infos.getString("dateFin"),
                infos.getDouble("latitude"), infos.getDouble("longitude"), infos.getBoolean("lieuApproximatif"), infos.getString("indicationsAcces"));
        return new ObservationPublique(id, auteur, objet.getString("auteurPseudo"), objet.getLong("publieeLe"), informations,
                objet.isNull("espece") ? null : EspeceDeclaree.depuisJson(objet.getJSONObject("espece")),
                objet.optBoolean("audio", false),
                objet.isNull("groupe") ? null : GroupeResume.depuisJson(objet.getJSONObject("groupe")),
                objet.optString("visibilite", "public"));
    }

    public static JSONObject informationsJson(InformationsObservation infos) throws JSONException {
        return new JSONObject().put("nomPlante", infos.getNomPlante()).put("lieu", infos.getLieu()).put("description", infos.getDescription())
                .put("dateDebut", infos.getDateDebut()).put("dateFin", infos.getDateFin()).put("latitude", infos.getLatitude())
                .put("longitude", infos.getLongitude()).put("lieuApproximatif", infos.getLieuApproximatif()).put("indicationsAcces", infos.getIndicationsAcces());
    }
}
