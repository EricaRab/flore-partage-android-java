package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;

/** Informations publiques de GBIF ; elles ne remplacent pas le nom déclaré de l'observation. */
public final class FicheBotanique {
    public static final String REFERENTIEL = "d7dddbf4-2cf0-4f39-9b2a-bb099caae36c";
    public final String nomRecherche, correspondance, identifiant, nomScientifique, rang, statut,
            identifiantAccepte, nomAccepte, rangAccepte, regne, famille, genre, identifiantGenre;
    public final boolean synonyme;
    public final long consulteeLe;

    private FicheBotanique(JSONObject objet) throws JSONException {
        nomRecherche = texte(objet, "nomRecherche", true);
        correspondance = texte(objet, "correspondance", true);
        if (!Arrays.asList("EXACT", "VARIANT", "FUZZY", "HIGHERRANK", "NONE").contains(correspondance)
                || !REFERENTIEL.equals(objet.getString("referentiel"))) throw new JSONException("Référentiel inattendu");
        identifiant = identifiant(objet, "identifiant");
        identifiantAccepte = identifiant(objet, "identifiantAccepte");
        nomScientifique = texte(objet, "nomScientifique", !correspondance.equals("NONE"));
        nomAccepte = texte(objet, "nomAccepte", !correspondance.equals("NONE"));
        rangAccepte = texte(objet, "rangAccepte", false);
        rang = texte(objet, "rang", !correspondance.equals("NONE"));
        statut = texte(objet, "statut", !correspondance.equals("NONE"));
        regne = texte(objet, "regne", !correspondance.equals("NONE"));
        famille = texte(objet, "famille", false); genre = texte(objet, "genre", false);
        identifiantGenre = identifiant(objet, "identifiantGenre");
        synonyme = objet.getBoolean("synonyme"); consulteeLe = objet.getLong("consulteeLe");
        if (consulteeLe <= 0 || (!correspondance.equals("NONE")
                && (identifiant == null || identifiantAccepte == null || !"Plantae".equals(regne))))
            throw new JSONException("Fiche incomplète");
    }
    public static FicheBotanique depuisJson(JSONObject objet) throws JSONException { return new FicheBotanique(objet); }
    public boolean trouvee() { return !correspondance.equals("NONE"); }
    public boolean peutAssocier() { return trouvee() && "SPECIES".equals(rangAccepte); }
    public String lienGbif() { return "https://www.gbif.org/fr/species/" + identifiantAccepte; }

    private static String texte(JSONObject objet, String cle, boolean obligatoire) throws JSONException {
        if (objet.isNull(cle)) {
            if (obligatoire) throw new JSONException("Champ absent");
            return null;
        }
        Object valeur = objet.get(cle);
        if (!(valeur instanceof String) || ((String) valeur).isEmpty() || ((String) valeur).length() > 500)
            throw new JSONException("Texte invalide");
        return (String) valeur;
    }
    private static String identifiant(JSONObject objet, String cle) throws JSONException {
        String valeur = texte(objet, cle, false);
        if (valeur != null && !valeur.matches("[1-9][0-9]{0,14}")) throw new JSONException("Identifiant GBIF invalide");
        return valeur;
    }
}
