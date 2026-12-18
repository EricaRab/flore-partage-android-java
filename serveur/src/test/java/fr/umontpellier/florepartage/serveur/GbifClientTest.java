package fr.umontpellier.florepartage.serveur;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

/** Serveur HTTP local déterministe ; aucun accès à GBIF dans les tests automatiques. */
class GbifClientTest {
    private HttpServer serveur;
    private GbifClient client;
    private final AtomicReference<String> corps = new AtomicReference<>();
    private final AtomicReference<String> chemin = new AtomicReference<>();
    private final AtomicReference<String> autorisation = new AtomicReference<>();
    private final AtomicInteger statut = new AtomicInteger(200), appels = new AtomicInteger();
    private final AtomicInteger delai = new AtomicInteger();
    private static final Instant DATE = Instant.parse("2026-11-23T12:00:00Z");

    @BeforeEach void preparer() throws IOException {
        corps.set(fixture("exact"));
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/match", echange -> {
            appels.incrementAndGet(); chemin.set(echange.getRequestURI().toString());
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
        client = new GbifClient(Clock.fixed(DATE, ZoneOffset.UTC), URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/match"), 500);
    }
    @AfterEach void arreter() { if (serveur != null) serveur.stop(0); }

    @Test void nomExactEtParametresSansPhotoNiCompte() {
        FicheBotanique fiche = client.chercher("  Quercus robur  ");
        assertEquals("EXACT", fiche.correspondance()); assertEquals("2878688", fiche.identifiantAccepte());
        assertEquals("Quercus robur L.", fiche.nomScientifique()); assertEquals("Fagaceae", fiche.famille());
        assertEquals("Quercus", fiche.genre()); assertEquals("2877951", fiche.identifiantGenre());
        assertEquals(DATE.toEpochMilli(), fiche.consulteeLe());
        assertTrue(chemin.get().contains("scientificName=Quercus+robur"));
        assertTrue(chemin.get().contains("kingdom=Plantae&strict=false&checklistKey=" + GbifClient.REFERENTIEL));
        assertEquals(4, chemin.get().substring(chemin.get().indexOf('?')+1).split("&").length);
        assertNull(autorisation.get());
    }
    @Test void nomAbsentResteAbsent() throws IOException {
        corps.set(fixture("absent"));
        FicheBotanique fiche = client.chercher("PlanteImaginaireXYZ123");
        assertEquals("NONE", fiche.correspondance()); assertNull(fiche.identifiant()); assertNull(fiche.genre());
    }
    @Test void rechercheParIdentifiantEtRangAccepte() {
        FicheBotanique fiche = client.parIdentifiant("2878688");
        assertEquals("SPECIES", fiche.rangAccepte());
        assertTrue(chemin.get().contains("usageKey=2878688&checklistKey=" + GbifClient.REFERENTIEL));
        assertFalse(chemin.get().contains("scientificName"));
        assertEquals(400, assertThrows(ErreurApi.class, () -> client.parIdentifiant("../taxon")).getStatut());
    }
    @Test void repliSurRegneFourniNestPasUneIdentification() throws IOException {
        corps.set(fixture("repli_regne"));
        assertEquals("NONE", client.chercher("PlanteImaginaireXYZ123").correspondance());
    }
    @Test void varianteGenreEtRangSuperieurRestentDistingues() throws IOException {
        corps.set(fixture("variante"));
        assertEquals("VARIANT", client.chercher("Quercus robr").correspondance());
        corps.set(fixture("genre"));
        assertEquals("GENUS", client.chercher("Quercus").rang());
        corps.set(fixture("rang_superieur"));
        FicheBotanique fiche = client.chercher("Lycopersicon esculentum");
        assertEquals("HIGHERRANK", fiche.correspondance()); assertEquals("GENUS", fiche.rang());
    }
    @Test void synonymeGardeNomTrouveEtNomAccepte() throws IOException {
        corps.set(fixture("synonyme"));
        FicheBotanique fiche = client.chercher("Chene");
        assertTrue(fiche.synonyme()); assertEquals("Chone Dulac", fiche.nomScientifique());
        assertEquals("Eupatorium L.", fiche.nomAccepte()); assertEquals("3142374", fiche.identifiantAccepte());
        assertEquals("VARIANT", fiche.correspondance(), "Ce nom approchant ne doit pas devenir un chêne confirmé");
    }
    @Test void regneNonVegetalNonPresenteCommePlante() throws IOException {
        corps.set(fixture("exact").replace("Plantae", "Animalia"));
        assertEquals("NONE", client.chercher("Nom quelconque").correspondance());
    }
    @Test void saisiesInvalidesRefuseesAvantReseau() {
        for (String nom : new String[]{"", "  ", "x", "x".repeat(101), "Quercus\nrobur"})
            assertEquals(400, assertThrows(ErreurApi.class, () -> client.chercher(nom)).getStatut());
        assertEquals(0, appels.get());
    }
    @Test void esperluetteEncodeeNeDevientPasParametre() {
        client.chercher("Nom & autre");
        assertTrue(chemin.get().contains("scientificName=Nom+%26+autre&"));
        assertEquals(4, chemin.get().substring(chemin.get().indexOf('?')+1).split("&").length);
    }
    @Test void erreursHttpEtRedirectionTraiteesSansSecondAppel() {
        statut.set(429);
        assertEquals(503, assertThrows(ErreurApi.class, () -> client.chercher("Quercus robur")).getStatut());
        statut.set(500);
        assertEquals(502, assertThrows(ErreurApi.class, () -> client.chercher("Quercus robur")).getStatut());
        statut.set(302);
        assertEquals(502, assertThrows(ErreurApi.class, () -> client.chercher("Quercus robur")).getStatut());
        assertEquals(3, appels.get());
    }
    @Test void jsonMalformeIncompletOuTropVolumineuxRefuse() {
        for (String invalide : new String[]{"{illisible", "{}", "[]", "null", "x".repeat(128*1024+1)}) {
            corps.set(invalide);
            assertEquals(502, assertThrows(ErreurApi.class, () -> client.chercher("Quercus robur")).getStatut());
        }
    }
    @Test void serveurLentNeBloquePasIndefiniment() {
        delai.set(500);
        GbifClient rapide = new GbifClient(Clock.fixed(DATE, ZoneOffset.UTC),
                URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/match"), 100);
        assertEquals(502, assertThrows(ErreurApi.class, () -> rapide.chercher("Quercus robur")).getStatut());
    }
    private String fixture(String nom) throws IOException {
        try (var entree = getClass().getResourceAsStream("/gbif/" + nom + ".json")) {
            if (entree == null) throw new IOException("Fixture absente");
            return new String(entree.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
