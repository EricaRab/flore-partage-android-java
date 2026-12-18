package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Groupe reçu du serveur, avec l'appartenance du compte connecté. */
public final class GroupePublic {
    public final String id, nom, proprietairePseudo;
    public final boolean membre;
    public final long nombreMembres;

    private GroupePublic(String id, String nom, String proprietairePseudo, boolean membre, long nombreMembres) {
        this.id = id; this.nom = nom; this.proprietairePseudo = proprietairePseudo;
        this.membre = membre; this.nombreMembres = nombreMembres;
    }

    public static GroupePublic depuisJson(JSONObject objet) throws JSONException {
        String id = objet.getString("id"), nom = objet.getString("nom");
        try { if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException erreur) { throw new JSONException("Groupe mal formé"); }
        if (nom.isEmpty() || nom.length() > 80) throw new JSONException("Groupe mal formé");
        long membres = objet.getLong("nombreMembres");
        if (membres < 1) throw new JSONException("Groupe mal formé");
        return new GroupePublic(id, nom, objet.getString("proprietairePseudo"),
                objet.getBoolean("membre"), membres);
    }
}
