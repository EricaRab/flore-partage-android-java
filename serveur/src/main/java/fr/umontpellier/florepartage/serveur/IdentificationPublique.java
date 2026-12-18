package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Réponse de l'identification Pl@ntNet pour une photo. */
public record IdentificationPublique(List<CandidatIdentification> candidats) { }
