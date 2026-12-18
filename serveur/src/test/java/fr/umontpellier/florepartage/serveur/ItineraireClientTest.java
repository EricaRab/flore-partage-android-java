package fr.umontpellier.florepartage.serveur;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Serveur OSRM local déterministe ; aucun accès Internet dans les tests automatiques. */
class ItineraireClientTest {
    private HttpServer serveur;
    private ItineraireClient client;
    private final AtomicReference<String> corps = new AtomicReference<>();
    private final AtomicReference<String> chemin = new AtomicReference<>();
    private final AtomicReference<String> agent = new AtomicReference<>();
    private final AtomicReference<String> autorisation = new AtomicReference<>();
    private final AtomicInteger statut = new AtomicInteger(200), appels = new AtomicInteger(), delai = new AtomicInteger();

    @BeforeEach void preparer() throws IOException {
        corps.set(fixture("ok"));
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/route/v1/driving", echange -> {
            appels.incrementAndGet(); chemin.set(echange.getRequestURI().toString());
            agent.set(echange.getRequestHeaders().getFirst("User-Agent"));
            autorisation.set(echange.getRequestHeaders().getFirst("Authorization"));
            if (delai.get() > 0) {
                try { Thread.sleep(delai.get()); }
                catch (InterruptedException erreur) { Thread.currentThread().interrupt(); }
            }
            byte[] reponse = corps.get().getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().set("Content-Type", "application/json");
            if (statut.get() == 302) echange.getResponseHeaders().set("Location", "/destination-interdite");
            echange.sendResponseHeaders(statut.get(), reponse.length);
            try (var sortie = echange.getResponseBody()) { sortie.write(reponse); }
        });
        serveur.start();
        client = new ItineraireClient(URI.create("http://127.0.0.1:" + serveur.getAddress().getPort()
                + "/route/v1/driving/"), 500);
    }
    @AfterEach void arreter() { if (serveur != null) serveur.stop(0); }

    @Test void calculeDistanceDureeEtTraceSansCompte() {
        ItinerairePublic itineraire = client.calculer(43.63, 3.86, 43.64, 3.87);
        assertEquals(2422, itineraire.distanceMetres());
        assertEquals(421, itineraire.dureeSecondes());
        assertEquals(3, itineraire.points().size());
        assertEquals(43.63, itineraire.points().get(0).latitude());
        assertEquals(3.86, itineraire.points().get(0).longitude());
        assertTrue(chemin.get().contains("3.86,43.63;3.87,43.64"));
        assertTrue(chemin.get().contains("overview=full&geometries=geojson"));
        assertTrue(agent.get().startsWith("FlorePartage/"));
        assertNull(autorisation.get());
    }

    @Test void refuseCoordonneesInvalidesAvantReseau() {
        assertEquals(400, assertThrows(ErreurApi.class, () -> client.calculer(91, 3.86, 43.64, 3.87)).getStatut());
        assertEquals(400, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 181, 43.64, 3.87)).getStatut());
        assertEquals(400, assertThrows(ErreurApi.class, () -> client.calculer(Double.NaN, 3.86, 43.64, 3.87)).getStatut());
        assertEquals(0, appels.get());
    }

    @Test void distingueAbsenceDeRouteEtPannes() throws Exception {
        corps.set(fixture("sans_route"));
        assertEquals(404, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
        statut.set(429);
        assertEquals(503, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
        statut.set(500);
        assertEquals(502, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
        statut.set(302);
        assertEquals(502, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
    }

    @Test void refuseReponseInvalideOuTropLongue() {
        for (String invalide : new String[]{"{illisible", "{}", "[]", "null",
                "{\"code\":\"Ok\",\"routes\":[]}",
                "{\"code\":\"Ok\",\"routes\":[{\"distance\":1,\"duration\":1,\"geometry\":{\"coordinates\":[[\"x\",1]]}}]}",
                "x".repeat(512 * 1024 + 1)}) {
            corps.set(invalide);
            assertEquals(502, assertThrows(ErreurApi.class, () -> client.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
        }
    }

    @Test void serveurLentNeBloquePasIndefiniment() {
        delai.set(500);
        ItineraireClient rapide = new ItineraireClient(URI.create("http://127.0.0.1:"
                + serveur.getAddress().getPort() + "/route/v1/driving/"), 100);
        assertEquals(502, assertThrows(ErreurApi.class, () -> rapide.calculer(43.63, 3.86, 43.64, 3.87)).getStatut());
    }

    private String fixture(String nom) throws IOException {
        try (var entree = getClass().getResourceAsStream("/itineraire/" + nom + ".json")) {
            if (entree == null) throw new IOException("Fixture absente");
            return new String(entree.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
