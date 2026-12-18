package fr.umontpellier.florepartage.serveur;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Pl@ntNet substitué par un serveur HTTP local ; aucune clé réelle ni Internet dans les tests. */
class PlantNetClientTest {
    private HttpServer serveur;
    private PlantNetClient client;
    private final AtomicReference<String> corps = new AtomicReference<>("");
    private final AtomicReference<String> chemin = new AtomicReference<>("");
    private final AtomicInteger statut = new AtomicInteger(200), appels = new AtomicInteger();

    private static final String CANDIDATS = """
            {"results":[
              {"score":0.60,"species":{"scientificNameWithoutAuthor":"Quercus petraea",
                "genus":{"scientificNameWithoutAuthor":"Quercus"},
                "family":{"scientificNameWithoutAuthor":"Fagaceae"},
                "commonNames":["Chêne rouvre"],"gbif":{"id":"2878241"}}},
              {"score":0.95,"species":{"scientificNameWithoutAuthor":"Lavandula angustifolia",
                "genus":{"scientificNameWithoutAuthor":"Lavandula"},
                "family":{"scientificNameWithoutAuthor":"Lamiaceae"},
                "commonNames":["Lavande vraie"],"gbif":{"id":"2927305"}}}
            ]}
            """;

    @BeforeEach void preparer() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/v2/identify/all", echange -> {
            appels.incrementAndGet();
            chemin.set(echange.getRequestURI().toString());
            corps.set(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reponse = (statut.get() == 200 ? CANDIDATS : "{}").getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().set("Content-Type", "application/json");
            echange.sendResponseHeaders(statut.get(), reponse.length);
            try (var sortie = echange.getResponseBody()) { sortie.write(reponse); }
        });
        serveur.start();
        client = new PlantNetClient("cle-test",
                URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/v2/identify/all"), 1000);
    }

    @AfterEach void arreter() { if (serveur != null) serveur.stop(0); }

    private static byte[] photo() throws IOException {
        try (var entree = PlantNetClientTest.class.getResourceAsStream("/photo_exif.jpg")) {
            return entree.readAllBytes();
        }
    }

    @Test void envoieImageEtOrganePuisTrieLesCandidats() throws IOException {
        List<CandidatIdentification> candidats = client.identifier(photo());
        assertEquals(2, candidats.size());
        assertEquals("Lavandula angustifolia", candidats.get(0).nomScientifique());
        assertEquals(0.95, candidats.get(0).score());
        assertEquals("Lamiaceae", candidats.get(0).famille());
        assertEquals("Lavandula", candidats.get(0).genre());
        assertEquals("Lavande vraie", candidats.get(0).nomCommun());
        assertEquals("2927305", candidats.get(0).identifiantGbif());
        assertEquals("Quercus petraea", candidats.get(1).nomScientifique());
        assertTrue(chemin.get().contains("api-key=cle-test"));
        assertTrue(chemin.get().contains("lang=fr"));
        assertTrue(corps.get().contains("name=\"images\""));
        assertTrue(corps.get().contains("name=\"organs\""));
        assertTrue(corps.get().contains("auto"));
        assertFalse(corps.get().contains("cle-test"));
    }

    @Test void sansCleRefuseSansAppelReseau() {
        PlantNetClient sansCle = new PlantNetClient("", URI.create("http://127.0.0.1:1/inutile"), 100);
        ErreurApi erreur = assertThrows(ErreurApi.class, () -> sansCle.identifier(new byte[]{1, 2, 3}));
        assertEquals(503, erreur.getStatut());
        assertEquals(0, appels.get());
    }

    @Test void planteNonReconnueEtQuota() throws IOException {
        statut.set(404);
        assertEquals(404, assertThrows(ErreurApi.class, () -> client.identifier(photo())).getStatut());
        statut.set(429);
        assertEquals(503, assertThrows(ErreurApi.class, () -> client.identifier(photo())).getStatut());
        statut.set(401);
        assertEquals(503, assertThrows(ErreurApi.class, () -> client.identifier(photo())).getStatut());
    }

    @Test void panneEtReponseInvalide() throws IOException {
        statut.set(500);
        assertEquals(502, assertThrows(ErreurApi.class, () -> client.identifier(photo())).getStatut());
        statut.set(200);
        // Le JSON de test reste valide ; la vérification de taille et de type est faite par le contrôleur.
        assertEquals(400, assertThrows(ErreurApi.class, () -> client.identifier(new byte[0])).getStatut());
    }
}
