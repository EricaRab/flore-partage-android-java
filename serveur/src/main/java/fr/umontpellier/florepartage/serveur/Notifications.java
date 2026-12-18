package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Liste des notifications du compte connecté et nombre de non-lues. */
public record Notifications(List<NotificationPublique> notifications, long nonLues) { }
