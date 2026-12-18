package fr.umontpellier.florepartage.serveur;

/**
 * Profil public d'un membre : identité, compteurs du réseau et état du suivi
 * pour le compte qui consulte la fiche.
 */
public record ProfilPublic(String id, String pseudo, long abonnes, long abonnements,
                           long observations, boolean suivi, boolean moi) { }
