package fr.umontpellier.florepartage.serveur;

/** Nombre de « J'aime » et indication si le compte connecté a déjà aimé la publication. */
public record LikesPublics(long nombre, boolean aime) { }
