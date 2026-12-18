package fr.umontpellier.florepartage;

/** Point du tracé, dans l'ordre latitude/longitude utilisé par osmdroid. */
public final class PointItineraire {
    public final double latitude, longitude;
    public PointItineraire(double latitude, double longitude) {
        this.latitude = latitude; this.longitude = longitude;
    }
}
