package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Commentaire reçu du serveur ; aucune donnée privée du compte n'est conservée. */
public final class CommentairePublic {
    private final String id, auteurPseudo, texte;
    private final long creeLe;

    private CommentairePublic(String id, String auteurPseudo, String texte, long creeLe) {
        this.id = id; this.auteurPseudo = auteurPseudo; this.texte = texte; this.creeLe = creeLe;
    }

    public String getId() { return id; }
    public String getAuteurPseudo() { return auteurPseudo; }
    public String getTexte() { return texte; }
    public long getCreeLe() { return creeLe; }

    public static CommentairePublic depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id"), pseudo = objet.getString("auteurPseudo"), texte = objet.getString("texte");
        long date = objet.getLong("creeLe");
        try {
            if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException erreur) {
            throw new JSONException("Commentaire mal formé");
        }
        if (pseudo.isEmpty() || texte.isEmpty() || texte.length() > 500 || date <= 0) {
            throw new JSONException("Commentaire mal formé");
        }
        return new CommentairePublic(id, pseudo, texte, date);
    }
}
