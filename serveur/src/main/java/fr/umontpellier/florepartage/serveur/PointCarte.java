package fr.umontpellier.florepartage.serveur;

/** Point affiché sur la carte publique. */
public record PointCarte(String id, String nomPlante, String lieu, double latitude,
                         double longitude, boolean lieuApproximatif, String auteurPseudo) { }
