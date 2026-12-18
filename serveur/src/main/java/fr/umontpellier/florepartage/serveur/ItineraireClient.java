package fr.umontpellier.florepartage.serveur;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Client HTTP du service OSRM pour calculer un itinéraire routier.
 */
@Service
public class ItineraireClient {
    private static final URI API = URI.create("https://router.project-osrm.org/route/v1/driving/");
    private static final int MAX_OCTETS = 512 * 1024;
    private final URI api;
    private final int delaiLecture;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public ItineraireClient() { this(API, 5000); }

    // Adresse de substitution réservée aux tests du même package.
    ItineraireClient(URI api, int delaiLecture) {
        String base = api.toString();
        this.api = URI.create(base.endsWith("/") ? base : base + "/");
        this.delaiLecture = delaiLecture;
    }

    public ItinerairePublic calculer(double departLatitude, double departLongitude,
                                     double arriveeLatitude, double arriveeLongitude) {
        verifier(departLatitude, departLongitude);
        verifier(arriveeLatitude, arriveeLongitude);
        return consulter(departLatitude, departLongitude, arriveeLatitude, arriveeLongitude);
    }

    private ItinerairePublic consulter(double departLatitude, double departLongitude,
                                       double arriveeLatitude, double arriveeLongitude) {
        HttpURLConnection connexion = null;
        try {
            URI demande = URI.create(api.toString() + departLongitude + "," + departLatitude + ";"
                    + arriveeLongitude + "," + arriveeLatitude
                    + "?overview=full&geometries=geojson&steps=false");
            connexion = (HttpURLConnection) demande.toURL().openConnection();
            connexion.setConnectTimeout(3000); connexion.setReadTimeout(delaiLecture);
            connexion.setInstanceFollowRedirects(false); connexion.setUseCaches(false);
            connexion.setRequestProperty("Accept", "application/json");
            connexion.setRequestProperty("User-Agent", "FlorePartage/0.16 (projet universitaire Android)");
            int statut = connexion.getResponseCode();
            if (statut == 429 || statut == 503)
                throw new ErreurApi(503, "Le service d’itinéraire est momentanément indisponible. Réessayez plus tard.");
            if (statut != 200 || connexion.getContentType() == null || !connexion.getContentType().contains("json"))
                throw new IOException("Réponse OSRM inattendue");
            try (InputStream entree = connexion.getInputStream()) {
                byte[] octets = entree.readNBytes(MAX_OCTETS + 1);
                if (octets.length > MAX_OCTETS) throw new IOException("Réponse OSRM trop longue");
                return convertir(json.readTree(octets));
            }
        } catch (IOException | IllegalArgumentException | JacksonException erreur) {
            throw new ErreurApi(502, "Le calcul de l’itinéraire a échoué. Vérifiez Internet sur le serveur, puis réessayez.");
        } finally { if (connexion != null) connexion.disconnect(); }
    }

    private ItinerairePublic convertir(JsonNode reponse) throws IOException {
        if (reponse == null || !reponse.isObject()) throw new IOException("JSON OSRM absent");
        String code = reponse.path("code").asString();
        if ("NoRoute".equals(code)) throw new ErreurApi(404, "Aucun itinéraire n’a été trouvé entre ces deux points.");
        if (!"Ok".equals(code)) throw new IOException("Code OSRM inattendu");
        JsonNode routes = reponse.path("routes");
        if (!routes.isArray() || routes.size() == 0) throw new IOException("Itinéraire absent");
        JsonNode route = routes.get(0), distance = route.path("distance"), duree = route.path("duration");
        if (!distance.isNumber() || !duree.isNumber() || distance.asDouble() < 0 || duree.asDouble() < 0)
            throw new IOException("Distance ou durée invalide");
        JsonNode coordonnees = route.path("geometry").path("coordinates");
        if (!coordonnees.isArray() || coordonnees.size() < 2 || coordonnees.size() > 5000)
            throw new IOException("Géométrie absente ou trop longue");
        List<PointItineraire> points = new ArrayList<>();
        for (JsonNode coordonnee : coordonnees) {
            if (!coordonnee.isArray() || coordonnee.size() < 2
                    || !coordonnee.get(0).isNumber() || !coordonnee.get(1).isNumber())
                throw new IOException("Point OSRM invalide");
            double longitude = coordonnee.get(0).asDouble(), latitude = coordonnee.get(1).asDouble();
            verifierPoint(latitude, longitude);
            points.add(new PointItineraire(latitude, longitude));
        }
        return new ItinerairePublic(Math.round(distance.asDouble()), Math.round(duree.asDouble()), points);
    }

    private void verifier(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180)
            throw new ErreurApi(400, "Les coordonnées de l’itinéraire sont invalides.");
    }

    private void verifierPoint(double latitude, double longitude) throws IOException {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180)
            throw new IOException("Coordonnée OSRM invalide");
    }
}
