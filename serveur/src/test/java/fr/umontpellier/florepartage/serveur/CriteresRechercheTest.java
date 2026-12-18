package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CriteresRechercheTest {
    private static final String AUTEUR_A = UUID.randomUUID().toString(), AUTEUR_B = UUID.randomUUID().toString();
    private static ObservationPublique observation(String auteur, String lieu, double latitude, double longitude) {
        return new ObservationPublique(UUID.randomUUID().toString(), new DemandeObservation("Quercus robur", lieu, "",
                "2026-11-20", "2026-11-22", latitude, longitude, false, ""), auteur, "Même pseudo", 1);
    }
    private CriteresRecherche criteres(String lieu, String auteur, String debut, String fin, Double latitude, Double longitude, Double rayon) {
        return new CriteresRecherche(lieu, auteur, debut, fin, latitude, longitude, rayon);
    }

    @Test void lieuIgnoreCasseAccentsEtApostrophes() {
        var observation = observation(AUTEUR_A, "Jardin de l’École & serre", 43.63, 3.86);
        assertTrue(criteres("  L'ECOLE & SERRE  ", null, null, null, null, null, null).correspond(observation));
        assertFalse(criteres("Triolet", null, null, null, null, null, null).correspond(observation));
        assertFalse(criteres(".*", null, null, null, null, null, null).correspond(observation), "Le lieu est du texte littéral");
    }

    @Test void rechercheUneIntersectionDePeriodesAvecBornesInclusives() {
        var observation = observation(AUTEUR_A, "Campus", 43.63, 3.86);
        assertTrue(criteres("", null, "2026-11-22", "2026-11-22", null, null, null).correspond(observation));
        assertTrue(criteres("", null, "2026-11-19", "2026-11-20", null, null, null).correspond(observation));
        assertFalse(criteres("", null, "2026-11-23", null, null, null, null).correspond(observation));
        assertFalse(criteres("", null, null, "2026-11-19", null, null, null).correspond(observation));
    }

    @Test void auteurEstExactEtLesCriteresSeCumulent() {
        var a = observation(AUTEUR_A, "Campus", 43.63, 3.86);
        var b = observation(AUTEUR_B, "Campus", 43.63, 3.86);
        var recherche = criteres("campus", AUTEUR_A, "2026-11-21", "2026-11-21", 43.63, 3.86, 1.0);
        assertTrue(recherche.correspond(a));
        assertFalse(recherche.correspond(b), "Deux comptes peuvent avoir le même pseudo");
        assertFalse(criteres("Jardin", AUTEUR_A, null, null, null, null, null).correspond(a));
    }

    @Test void distanceEnKilometresEtPassageDeLAntimeridien() {
        assertEquals(0, CriteresRecherche.distanceKm(43, 3, 43, 3), 1e-10);
        assertEquals(111.19508, CriteresRecherche.distanceKm(0, 0, 0, 1), 1e-5);
        assertEquals(22.23902, CriteresRecherche.distanceKm(0, 179.9, 0, -179.9), 1e-5);
        assertEquals(20015.11444, CriteresRecherche.distanceKm(0, 0, 0, 180), 1e-5);
        var observation = observation(AUTEUR_A, "Test", 0, 1);
        assertTrue(criteres("", null, null, null, 0.0, 0.0, 111.2).correspond(observation));
        assertFalse(criteres("", null, null, null, 0.0, 0.0, 111.1).correspond(observation));
    }

    @Test void donneesIncompletesOuInvalidesRefusees() {
        assert400(() -> criteres("x".repeat(201), null, null, null, null, null, null));
        assert400(() -> criteres("", "invalide", null, null, null, null, null));
        assert400(() -> criteres("", null, "2026-02-30", null, null, null, null));
        assert400(() -> criteres("", null, "2026-11-23", "2026-11-20", null, null, null));
        assert400(() -> criteres("", null, null, null, 43.0, null, 5.0));
        assert400(() -> criteres("", null, null, null, 91.0, 3.0, 5.0));
        assert400(() -> criteres("", null, null, null, 43.0, Double.NaN, 5.0));
        assert400(() -> criteres("", null, null, null, 43.0, 3.0, 0.0));
        assert400(() -> criteres("", null, null, null, 43.0, 3.0, 20001.0));
    }
    private void assert400(org.junit.jupiter.api.function.Executable action) {
        assertEquals(400, assertThrows(ErreurApi.class, action).getStatut());
    }
}
