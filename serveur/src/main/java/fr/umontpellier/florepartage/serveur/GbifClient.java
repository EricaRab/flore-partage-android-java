package fr.umontpellier.florepartage.serveur;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Set;

/**
 * Client HTTP de l'API GBIF v2, avec rapprochement des noms et gestion des synonymes.
 */
@Service
public class GbifClient {
    public static final String REFERENTIEL = "d7dddbf4-2cf0-4f39-9b2a-bb099caae36c";
    private static final URI API = URI.create("https://api.gbif.org/v2/species/match");
    private final Clock horloge;
    private final URI api;
    private final int delaiLecture;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public GbifClient(Clock horloge) { this(horloge, API, 5000); }

    // Adresse de substitution réservée aux tests du même package, jamais fournie par une demande HTTP.
    GbifClient(Clock horloge, URI api, int delaiLecture) {
        this.horloge = horloge; this.api = api; this.delaiLecture = delaiLecture;
    }

    public FicheBotanique chercher(String saisie) {
        String nom = saisie == null ? "" : saisie.trim();
        if (nom.length() < 2 || nom.length() > 100 || nom.chars().anyMatch(Character::isISOControl))
            throw new ErreurApi(400, "Saisissez un nom scientifique entre 2 et 100 caractères.");
        return consulter(nom, "scientificName=" + URLEncoder.encode(nom, StandardCharsets.UTF_8)
                + "&kingdom=Plantae&strict=false");
    }

    public FicheBotanique parIdentifiant(String identifiant) {
        if (identifiant == null || !identifiant.matches("[1-9][0-9]{0,14}"))
            throw new ErreurApi(400, "L’identifiant GBIF est invalide.");
        return consulter(identifiant, "usageKey=" + identifiant);
    }

    private FicheBotanique consulter(String nom, String parametres) {
        HttpURLConnection connexion = null;
        try {
            URI demande = URI.create(api + "?" + parametres + "&checklistKey=" + REFERENTIEL);
            connexion = (HttpURLConnection) demande.toURL().openConnection();
            connexion.setConnectTimeout(3000); connexion.setReadTimeout(delaiLecture);
            connexion.setInstanceFollowRedirects(false); connexion.setUseCaches(false);
            connexion.setRequestProperty("Accept", "application/json");
            connexion.setRequestProperty("User-Agent", "FlorePartage/0.11 (projet universitaire Android)");
            int statut = connexion.getResponseCode();
            if (statut == 429 || statut == 503)
                throw new ErreurApi(503, "GBIF est momentanément indisponible. Réessayez plus tard.");
            if (statut != 200 || connexion.getContentType() == null || !connexion.getContentType().contains("json"))
                throw new IOException("Réponse GBIF inattendue");
            try (InputStream entree = connexion.getInputStream()) {
                byte[] octets = entree.readNBytes(128 * 1024 + 1);
                if (octets.length > 128 * 1024) throw new IOException("Réponse GBIF trop longue");
                return convertir(nom, json.readTree(octets));
            }
        } catch (IOException | IllegalArgumentException | JacksonException erreur) {
            throw new ErreurApi(502, "La consultation de GBIF a échoué. Vérifiez Internet sur le serveur, puis réessayez.");
        } finally { if (connexion != null) connexion.disconnect(); }
    }

    private FicheBotanique convertir(String nom, JsonNode reponse) throws IOException {
        if (reponse == null || !reponse.isObject()) throw new IOException("JSON absent");
        String correspondance = texte(reponse.path("diagnostics"), "matchType", true);
        if (!Set.of("EXACT", "VARIANT", "FUZZY", "HIGHERRANK", "NONE").contains(correspondance))
            throw new IOException("Correspondance inconnue");
        long date = horloge.millis();
        if (correspondance.equals("NONE")) return vide(nom, date);
        JsonNode usage = reponse.path("usage"), classification = reponse.path("classification");
        String id = identifiant(usage, "key"), scientifique = texte(usage, "name", true);
        String rang = texte(usage, "rank", true), statut = texte(usage, "status", true);
        // Plantae est déjà fourni dans la demande : ce repli ne résout pas le nom saisi.
        if (correspondance.equals("HIGHERRANK") && rang.equals("KINGDOM")) return vide(nom, date);
        if (!classification.isArray()) throw new IOException("Classification absente");
        String regne = null, famille = null, genre = null, genreId = null;
        for (JsonNode taxon : classification) {
            String niveau = texte(taxon, "rank", true), etiquette = texte(taxon, "name", true);
            if (niveau.equals("KINGDOM")) regne = etiquette;
            if (niveau.equals("FAMILY")) famille = etiquette;
            if (niveau.equals("GENUS")) { genre = etiquette; genreId = identifiant(taxon, "key"); }
        }
        // La classification reçue doit bien être végétale, même si le paramètre kingdom a été envoyé.
        if (regne == null) throw new IOException("Règne absent");
        if (!regne.equals("Plantae")) return vide(nom, date);
        JsonNode synonyme = reponse.path("synonym");
        if (!synonyme.isBoolean()) throw new IOException("Statut de synonymie absent");
        boolean estSynonyme = synonyme.asBoolean();
        JsonNode accepte = estSynonyme ? reponse.path("acceptedUsage") : usage;
        return new FicheBotanique(nom, correspondance, id, scientifique, rang, statut, estSynonyme,
                identifiant(accepte, "key"), texte(accepte, "name", true), texte(accepte, "rank", true), regne, famille, genre, genreId, date, REFERENTIEL);
    }

    private FicheBotanique vide(String nom, long date) {
        return new FicheBotanique(nom, "NONE", null, null, null, null, false, null, null, null, null, null, null, null, date, REFERENTIEL);
    }
    private String identifiant(JsonNode objet, String cle) throws IOException {
        String valeur = texte(objet, cle, true);
        if (!valeur.matches("[1-9][0-9]{0,14}")) throw new IOException("Identifiant GBIF invalide");
        return valeur;
    }
    private String texte(JsonNode objet, String cle, boolean obligatoire) throws IOException {
        JsonNode champ = objet.path(cle);
        if (champ.isMissingNode() || champ.isNull()) {
            if (obligatoire) throw new IOException("Champ GBIF absent");
            return null;
        }
        if (!champ.isString() && !champ.isIntegralNumber()) throw new IOException("Type GBIF invalide");
        String texte = champ.asString();
        if (texte.isBlank() || texte.length() > 500) throw new IOException("Texte GBIF invalide");
        return texte;
    }
}
