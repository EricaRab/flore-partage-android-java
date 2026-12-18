package fr.umontpellier.florepartage.serveur;

/** Candidat renvoyé par Pl@ntNet pour une photo. */
public record CandidatIdentification(String nomScientifique, String nomCommun, String famille,
                                     String genre, double score, String identifiantGbif) { }
