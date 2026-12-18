package fr.umontpellier.florepartage.serveur;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Client HTTP de l'API Pl@ntNet ; la clé reste côté serveur.
 */
@Service
public class PlantNetClient {
    private static final URI API = URI.create("https://my-api.plantnet.org/v2/identify/all");
    private static final int MAX_REPONSE = 256 * 1024;
    private final String cle;
    private final URI api;
    private final int delaiLecture;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public PlantNetClient(@Value("${plantnet.api-key:}") String cle) {
        this(cle, API, 8000);
    }

    // Adresse de substitution réservée aux tests du même package.
    PlantNetClient(String cle, URI api, int delaiLecture) {
        this.cle = cle == null ? "" : cle.trim();
        this.api = api;
        this.delaiLecture = delaiLecture;
    }

    public boolean estConfigure() {
        return !cle.isEmpty();
    }

    /**
     * Envoie la photo à Pl@ntNet et renvoie les candidats triés.
     */
    public List<CandidatIdentification> identifier(byte[] image) {
        if (!estConfigure())
            throw new ErreurApi(503, "L’identification Pl@ntNet n’est pas configurée sur le serveur.");
        if (image == null || image.length == 0)
            throw new ErreurApi(400, "Choisissez une photo à identifier.");
        if (image.length > 4 * 1024 * 1024)
            throw new ErreurApi(413, "La photo dépasse la taille autorisée pour l’identification.");

        HttpURLConnection connexion = null;
        try {
            String adresse = api + "?api-key=" + URLEncoder.encode(cle, StandardCharsets.UTF_8) + "&lang=fr";
            connexion = (HttpURLConnection) URI.create(adresse).toURL().openConnection();
            connexion.setRequestMethod("POST");
            connexion.setConnectTimeout(3000);
            connexion.setReadTimeout(delaiLecture);
            connexion.setInstanceFollowRedirects(false);
            connexion.setUseCaches(false);
            connexion.setRequestProperty("Accept", "application/json");
            connexion.setRequestProperty("User-Agent", "FlorePartage/0.16 (projet universitaire Android)");

            String limite = "----FlorePartage" + UUID.randomUUID();
            byte[] debut = ("--" + limite + "\r\n"
                    + "Content-Disposition: form-data; name=\"images\"; filename=\"photo.jpg\"\r\n"
                    + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] fin = ("\r\n--" + limite + "\r\n"
                    + "Content-Disposition: form-data; name=\"organs\"\r\n\r\n"
                    + "auto\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8);
            connexion.setDoOutput(true);
            connexion.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + limite);
            connexion.setFixedLengthStreamingMode(debut.length + image.length + fin.length);
            try (OutputStream sortie = connexion.getOutputStream()) {
                sortie.write(debut);
                sortie.write(image);
                sortie.write(fin);
            }

            int statut = connexion.getResponseCode();
            if (statut == 404)
                throw new ErreurApi(404, "Aucune plante n’a été reconnue dans cette photo.");
            if (statut == 413)
                throw new ErreurApi(413, "La photo est trop volumineuse pour l’identification.");
            if (statut == 429 || statut == 503)
                throw new ErreurApi(503, "Le service d’identification est momentanément indisponible. Réessayez plus tard.");
            if (statut == 401 || statut == 403)
                throw new ErreurApi(503, "La clé Pl@ntNet est refusée par le service.");
            if (statut != 200 || connexion.getContentType() == null
                    || !connexion.getContentType().contains("json"))
                throw new IOException("Réponse Pl@ntNet inattendue");
            try (InputStream entree = connexion.getInputStream()) {
                byte[] octets = entree.readNBytes(MAX_REPONSE + 1);
                if (octets.length > MAX_REPONSE) throw new IOException("Réponse Pl@ntNet trop longue");
                return convertir(json.readTree(octets));
            }
        } catch (ErreurApi erreur) {
            throw erreur;
        } catch (IOException | JacksonException | IllegalArgumentException erreur) {
            throw new ErreurApi(502, "L’identification a échoué. Vérifiez Internet sur le serveur, puis réessayez.");
        } finally {
            if (connexion != null) connexion.disconnect();
        }
    }

    private List<CandidatIdentification> convertir(JsonNode racine) throws IOException {
        if (racine == null || !racine.isObject()) throw new IOException("JSON Pl@ntNet absent");
        JsonNode resultats = racine.path("results");
        if (!resultats.isArray() || resultats.isEmpty())
            throw new ErreurApi(404, "Aucune plante n’a été reconnue dans cette photo.");
        ArrayList<CandidatIdentification> candidats = new ArrayList<>();
        for (JsonNode resultat : resultats) {
            if (candidats.size() >= 5) break;
            JsonNode espece = resultat.path("species");
            String nom = texte(espece, "scientificNameWithoutAuthor");
            if (nom.isEmpty()) nom = texte(espece, "scientificName");
            if (nom.isEmpty()) continue;
            String famille = texte(espece.path("family"), "scientificNameWithoutAuthor");
            String genre = texte(espece.path("genus"), "scientificNameWithoutAuthor");
            String commun = "";
            JsonNode noms = espece.path("commonNames");
            if (noms.isArray() && !noms.isEmpty()) commun = noms.get(0).asString("");
            String gbif = texte(espece.path("gbif"), "id");
            double score = resultat.path("score").asDouble(0.0);
            if (score > 1.0) score = score / 100.0; // anciennes réponses en pourcentage
            score = Math.max(0.0, Math.min(1.0, score));
            candidats.add(new CandidatIdentification(nom, commun, famille, genre, score, gbif));
        }
        if (candidats.isEmpty())
            throw new ErreurApi(404, "Aucune plante n’a été reconnue dans cette photo.");
        candidats.sort(Comparator.comparingDouble(CandidatIdentification::score).reversed());
        return candidats;
    }

    private String texte(JsonNode noeud, String champ) {
        if (noeud == null || noeud.isMissingNode() || noeud.isNull()) return "";
        JsonNode valeur = noeud.path(champ);
        return valeur.isTextual() ? valeur.asString() : "";
    }
}
