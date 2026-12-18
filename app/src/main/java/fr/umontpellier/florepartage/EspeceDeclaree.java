package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

/** Identité taxonomique choisie, séparée du nom libre et de la photographie. */
public final class EspeceDeclaree {
    public final String identifiant, nomScientifique, identifiantGenre, genre, famille, referentiel;
    public final long associeeLe, consulteeLe;
    private EspeceDeclaree(JSONObject objet) throws JSONException {
        identifiant = cle(objet, "identifiant", true); nomScientifique = texte(objet, "nomScientifique", true);
        identifiantGenre = cle(objet, "identifiantGenre", false); genre = texte(objet, "genre", false);
        famille = texte(objet, "famille", false); referentiel = objet.getString("referentiel");
        associeeLe = objet.getLong("associeeLe"); consulteeLe = objet.getLong("consulteeLe");
        if (!FicheBotanique.REFERENTIEL.equals(referentiel) || associeeLe <= 0 || consulteeLe <= 0
                || (identifiantGenre == null) != (genre == null)) throw new JSONException("Espèce déclarée invalide");
    }
    public static EspeceDeclaree depuisJson(JSONObject objet) throws JSONException { return new EspeceDeclaree(objet); }
    public static EspeceDeclaree depuisFiche(FicheBotanique fiche) throws JSONException {
        if (!fiche.peutAssocier()) throw new JSONException("Choisissez une espèce précise");
        return depuisJson(new JSONObject().put("identifiant", fiche.identifiantAccepte).put("nomScientifique", fiche.nomAccepte)
                .put("identifiantGenre", fiche.identifiantGenre).put("genre", fiche.genre).put("famille", fiche.famille)
                .put("referentiel", FicheBotanique.REFERENTIEL).put("associeeLe", System.currentTimeMillis()).put("consulteeLe", fiche.consulteeLe));
    }
    public JSONObject versJson() throws JSONException {
        return new JSONObject().put("identifiant", identifiant).put("nomScientifique", nomScientifique)
                .put("identifiantGenre", identifiantGenre).put("genre", genre).put("famille", famille)
                .put("referentiel", referentiel).put("associeeLe", associeeLe).put("consulteeLe", consulteeLe);
    }
    static String cle(JSONObject objet, String nom, boolean obligatoire) throws JSONException {
        String valeur = texte(objet, nom, obligatoire);
        if (valeur != null && !valeur.matches("[1-9][0-9]{0,14}")) throw new JSONException("Identifiant botanique invalide");
        return valeur;
    }
    static String texte(JSONObject objet, String nom, boolean obligatoire) throws JSONException {
        if (objet.isNull(nom)) { if (obligatoire) throw new JSONException("Champ absent"); return null; }
        Object valeur = objet.get(nom);
        if (!(valeur instanceof String) || ((String) valeur).trim().isEmpty() || ((String) valeur).length() > 500)
            throw new JSONException("Texte botanique invalide");
        return (String) valeur;
    }
}
