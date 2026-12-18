package fr.umontpellier.florepartage.serveur;

/**
 * Notification telle que l'application l'affiche : qui a publié quoi, quand,
 * et si elle a déjà été lue.
 */
public record NotificationPublique(String id, String type, long creeLe, boolean lue,
                                   String acteurId, String acteurPseudo,
                                   String observationId, String observationNom,
                                   String observationLieu) { }
