package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Page de résultats du fil public : observations, auteurs et total. */
public record PageObservations(List<ObservationPublique> observations, int page, long total, boolean suite,
                               List<AuteurPublic> auteurs, CriteresRecherche criteres, List<ChoixBotanique> botaniques) { }
