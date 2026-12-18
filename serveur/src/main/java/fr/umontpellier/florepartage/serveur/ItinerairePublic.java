package fr.umontpellier.florepartage.serveur;

import java.util.List;

/** Itinéraire calculé par OSRM : points, distance et durée. */
public record ItinerairePublic(long distanceMetres, long dureeSecondes, List<PointItineraire> points) { }
