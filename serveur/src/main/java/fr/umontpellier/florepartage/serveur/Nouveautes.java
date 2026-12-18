package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Nouvelles observations depuis une date, pour les alertes locales. */
public record Nouveautes(List<ObservationPublique> observations, long maintenant) { }
