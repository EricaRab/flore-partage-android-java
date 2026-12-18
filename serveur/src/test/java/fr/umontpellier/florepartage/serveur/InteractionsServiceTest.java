package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class InteractionsServiceTest extends SupportTest {
    @Autowired private InteractionsService interactions;
    @Autowired private ObservationsService observations;
    @Autowired private ComptesService comptes;

    private static final String APPAREIL = UUID.randomUUID().toString();

    private String publier() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        return id;
    }

    private static DemandeObservation infos() {
        return new DemandeObservation("Plante", "Campus", "", "2026-11-20", "2026-11-20", 43.63, 3.86, true, "");
    }

    private static byte[] photo() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "JPEG", sortie);
        return sortie.toByteArray();
    }

    @Test void aimeEtRetire() throws Exception {
        String id = publier();
        assertEquals(0, interactions.likes(id).nombre());
        assertEquals(1, interactions.aimer(id, APPAREIL).nombre());
        assertEquals(1, interactions.aimer(id, APPAREIL).nombre()); // idempotent par appareil
        assertEquals(0, interactions.retirerAime(id, APPAREIL).nombre());
    }

    @Test void aimeLieAuCompte() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        assertFalse(interactions.likes(id, auth).aime());
        LikesPublics aime = interactions.aimer(id, auth, UUID.randomUUID().toString());
        assertTrue(aime.aime());
        assertEquals(1, aime.nombre());
        // Même compte depuis un autre appareil : le like n'est pas dupliqué.
        assertEquals(1, interactions.aimer(id, auth, UUID.randomUUID().toString()).nombre());
        assertTrue(interactions.likes(id, auth).aime());
        LikesPublics retire = interactions.retirerAime(id, auth, UUID.randomUUID().toString());
        assertFalse(retire.aime());
        assertEquals(0, retire.nombre());
    }

    @Test void signaleUneSeuleFois() throws Exception {
        String id = publier();
        assertTrue(interactions.signaler(id, APPAREIL, "spam").cree());
        assertFalse(interactions.signaler(id, APPAREIL, "spam").cree());
    }

    @Test void commenteEtRelit() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        CommentairePublic commentaire = interactions.commenter(auth, null, id, "Beau spécimen !");
        assertEquals("Alice", commentaire.auteurPseudo());
        assertEquals(1, interactions.commentaires(id).size());
    }

    @Test void commenteAnonymement() throws Exception {
        String id = publier();
        CommentairePublic commentaire = interactions.commenter(null, APPAREIL, id, "Vu près du mur.");
        assertEquals("Anonyme", commentaire.auteurPseudo());
        assertEquals(1, interactions.commentaires(id).size());
    }
}
