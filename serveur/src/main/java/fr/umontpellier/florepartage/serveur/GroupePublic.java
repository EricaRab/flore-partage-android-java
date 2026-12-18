package fr.umontpellier.florepartage.serveur;

/** Groupe exposé par l'API : nom, propriétaire et appartenance. */
public record GroupePublic(String id, String nom, String proprietaireId, String proprietairePseudo,
                           boolean membre, long nombreMembres) { }
