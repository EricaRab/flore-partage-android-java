package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(FakeGbifConfig.class)
public class EspecesServiceTest extends SupportTest {
    @Autowired private EspecesService especes;
    @Autowired private ObservationsService observations;
    @Autowired private ComptesService comptes;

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

    @Test void associeEtRetireEspece() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(), photo());
        EspecesService.Association association = especes.associer(auth, id, "2878688");
        assertTrue(association.creee());
        assertEquals("Quercus robur L.", association.espece().nomScientifique());
        assertEquals("Quercus robur L.", observations.chercher(id).espece().nomScientifique());
        especes.retirer(auth, id);
        assertNull(observations.chercher(id).espece());
    }
}
