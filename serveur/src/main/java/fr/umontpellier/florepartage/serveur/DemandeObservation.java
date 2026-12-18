package fr.umontpellier.florepartage.serveur;

/** Informations envoyées par l'application pour créer une observation. */
public record DemandeObservation(String nomPlante, String lieu, String description,
                                String dateDebut, String dateFin, Double latitude, Double longitude,
                                Boolean lieuApproximatif, String indicationsAcces) { }
