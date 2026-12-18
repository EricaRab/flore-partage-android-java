package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class ObservationsServiceTest extends SupportTest {
    @Autowired private ObservationsService observations;
    @Autowired private ComptesService comptes;

    private String inscrire() {
        return "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
    }

    private static DemandeObservation infos() {
        return new DemandeObservation("Plante", "Campus", "description", "2026-11-20", "2026-11-20",
                43.63, 3.86, true, "");
    }

    private static byte[] photo() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) image.setRGB(x, y, (x * 4) << 16 | (y * 4) << 8);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "JPEG", sortie);
        return sortie.toByteArray();
    }

    @Test void publieEtRelit() throws Exception {
        String auth = inscrire();
        String id = UUID.randomUUID().toString();
        ObservationsService.Publication publication = observations.publier(auth, id, infos(), photo());
        assertTrue(publication.creee());
        ObservationPublique relu = observations.chercher(id);
        assertEquals("Plante", relu.informations().nomPlante());
        assertEquals(1, observations.lister(0, 0).observations().size());
    }

    @Test void publieEstIdempotent() throws Exception {
        String auth = inscrire();
        String id = UUID.randomUUID().toString();
        assertTrue(observations.publier(auth, id, infos(), photo()).creee());
        assertFalse(observations.publier(auth, id, infos(), photo()).creee());
    }

    @Test void refuseIdentifiantDejaPrisParUnAutreContenu() throws Exception {
        String auth = inscrire();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        DemandeObservation autre = new DemandeObservation("Autre", "Lieu", "", "2026-11-20", "2026-11-20",
                43.63, 3.86, true, "");
        assertThrows(ErreurApi.class, () -> observations.publier(auth, id, autre, photo()));
    }

    @Test void brouillonLieAuCompte() throws Exception {
        String authA = inscrire();
        String authB = "Bearer " + comptes.inscrire("Bob", "bob@example.test", "MotDePasse123!").jeton();
        String id = UUID.randomUUID().toString();
        ObservationPublique brouillon = observations
                .publier(authA, id, infos(), photo(), null, null, true).observation();
        assertTrue(brouillon.brouillon());
        assertEquals(0, observations.lister(0, 0).observations().size());
        assertTrue(observations.nouveautes(0, null, null, authA).observations().isEmpty());
        assertEquals(1, observations.mesObservations(authA).size());
        assertEquals(0, observations.mesObservations(authB).size());
        assertEquals(id, observations.chercher(id, authA).id());
        assertThrows(ErreurApi.class, () -> observations.chercher(id, authB));
    }

    @Test void publieUnBrouillon() throws Exception {
        String auth = inscrire();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo(), null, null, true);
        ObservationPublique publiee = observations.publierBrouillon(auth, id, null);
        assertFalse(publiee.brouillon());
        assertEquals("public", publiee.visibilite());
        assertEquals(1, observations.lister(0, 0).observations().size());
        assertThrows(ErreurApi.class, () -> observations.publierBrouillon(auth, id, null));
    }

    @Test void supprime() throws Exception {
        String auth = inscrire();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        observations.supprimer(auth, id);
        assertThrows(ErreurApi.class, () -> observations.chercher(id));
    }
}
