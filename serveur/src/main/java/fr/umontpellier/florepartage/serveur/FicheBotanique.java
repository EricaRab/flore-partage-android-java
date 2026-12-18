package fr.umontpellier.florepartage.serveur;

/** Fiche GBIF d'une espèce : nom scientifique, famille et genre. */
public record FicheBotanique(String nomRecherche, String correspondance, String identifiant,
        String nomScientifique, String rang, String statut, boolean synonyme,
        String identifiantAccepte, String nomAccepte, String rangAccepte, String regne, String famille,
        String genre, String identifiantGenre, long consulteeLe, String referentiel) { }
