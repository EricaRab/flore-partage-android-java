package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Réponse des observations similaires. */
public record SimilairesPubliques(List<SimilairePublic> similaires) { }
