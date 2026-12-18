package fr.umontpellier.florepartage.serveur;

/** Session renvoyée à la connexion : jeton, expiration et compte. */
public record SessionCompte(String jeton, long expireLe, ProfilCompte compte) { }
