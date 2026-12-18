package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Réponse de la carte publique : liste de points géolocalisés. */
public record CartePublique(List<PointCarte> points) { }
