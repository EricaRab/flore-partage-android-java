package fr.umontpellier.florepartage.serveur;

/** État renvoyé par /api/etat : disponibilité et nombre d'observations. */
public record EtatServeur(String service, int versionApi, String etat,
                          String identifiant, long nombreObservations) {
}
