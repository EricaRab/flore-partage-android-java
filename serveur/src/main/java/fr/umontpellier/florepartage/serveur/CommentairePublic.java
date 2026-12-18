package fr.umontpellier.florepartage.serveur;

/** Commentaire exposé par l'API : auteur, texte et date. */
public record CommentairePublic(String id, String auteurPseudo, String texte, long creeLe) { }
