package fr.umontpellier.florepartage;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Réponse du serveur : distance, durée et tracé OSRM. */
public final class Itineraire {
    private final long distanceMetres, dureeSecondes;
    private final List<PointItineraire> points;

    private Itineraire(long distanceMetres, long dureeSecondes, List<PointItineraire> points) {
        this.distanceMetres = distanceMetres; this.dureeSecondes = dureeSecondes; this.points = points;
    }

    public long getDistanceMetres() { return distanceMetres; }
    public long getDureeSecondes() { return dureeSecondes; }
    public List<PointItineraire> getPoints() { return points; }

    public static Itineraire depuisJson(JSONObject objet) throws JSONException {
        long distance = objet.getLong("distanceMetres"), duree = objet.getLong("dureeSecondes");
        JSONArray tableau = objet.getJSONArray("points");
        if (distance < 0 || duree < 0 || tableau.length() < 2 || tableau.length() > 5000)
            throw new JSONException("Itinéraire mal formé");
        ArrayList<PointItineraire> points = new ArrayList<>();
        for (int i = 0; i < tableau.length(); i++) {
            JSONObject point = tableau.getJSONObject(i);
            double latitude = point.getDouble("latitude"), longitude = point.getDouble("longitude");
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                    || Math.abs(latitude) > 90 || Math.abs(longitude) > 180)
                throw new JSONException("Point d’itinéraire invalide");
            points.add(new PointItineraire(latitude, longitude));
        }
        return new Itineraire(distance, duree, points);
    }
}
