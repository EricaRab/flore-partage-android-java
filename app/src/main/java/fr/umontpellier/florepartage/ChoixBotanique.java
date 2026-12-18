package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Choix botanique retenu par l'utilisateur avant association à une observation.
 */
public final class ChoixBotanique {
    public final String identifiant, nomScientifique, identifiantGenre, genre;
    public ChoixBotanique(JSONObject objet) throws JSONException {
        identifiant = EspeceDeclaree.cle(objet, "identifiant", true);
        nomScientifique = EspeceDeclaree.texte(objet, "nomScientifique", true);
        identifiantGenre = EspeceDeclaree.cle(objet, "identifiantGenre", false);
        genre = EspeceDeclaree.texte(objet, "genre", false);
        if ((identifiantGenre == null) != (genre == null)) throw new JSONException("Genre incomplet");
    }
}
