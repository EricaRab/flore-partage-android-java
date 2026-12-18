package fr.umontpellier.florepartage.serveur;

/** Observation similaire : même espèce, même genre ou photo visuellement proche ({@code image}). */
public record SimilairePublic(ObservationPublique observation, String raison) { }
