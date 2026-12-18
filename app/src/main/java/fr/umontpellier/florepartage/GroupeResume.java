package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Référence minimale d'un groupe dans une publication. */
public final class GroupeResume {
    public final String id, nom;

    public GroupeResume(String id, String nom) {
        this.id = id; this.nom = nom;
    }

    public static GroupeResume depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id"), nom = objet.getString("nom");
        try { if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException erreur) { throw new JSONException("Groupe mal formé"); }
        if (nom.isEmpty() || nom.length() > 80) throw new JSONException("Groupe mal formé");
        return new GroupeResume(id, nom);
    }
}
