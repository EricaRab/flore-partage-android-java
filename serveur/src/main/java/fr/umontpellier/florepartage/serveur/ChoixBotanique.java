package fr.umontpellier.florepartage.serveur;

/** Espèce ou genre proposé dans les filtres botaniques. */
public record ChoixBotanique(String identifiant, String nomScientifique, String identifiantGenre, String genre) { }
