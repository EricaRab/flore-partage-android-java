package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(FakeGbifConfig.class)
public class SimilairesServiceTest extends SupportTest {
    @Autowired private ObservationsService observations;
    @Autowired private EspecesService especes;
    @Autowired private ComptesService comptes;

    private String publier(String auth, String nom, String especeGbif) throws Exception {
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos(nom), photo());
        if (especeGbif != null) especes.associer(auth, id, especeGbif);
        return id;
    }

    private static DemandeObservation infos(String nom) {
        return new DemandeObservation(nom, "Campus", "", "2026-11-20", "2026-11-20", 43.63, 3.86, true, "");
    }

    private static byte[] photo() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "JPEG", sortie);
        return sortie.toByteArray();
    }

    @Test void rapprocheParEspecePuisGenre() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String reference = publier(auth, "Référence", "2878688");
        String memeEspece = publier(auth, "Même espèce", "2878688");
        String memeGenre = publier(auth, "Même genre", "2878241");
        publier(auth, "Sans espèce", null);

        List<SimilairePublic> resultats = observations.similaires(reference, auth);
        assertEquals(2, resultats.size());
        assertEquals(memeEspece, resultats.get(0).observation().id());
        assertEquals("espece", resultats.get(0).raison());
        assertEquals(memeGenre, resultats.get(1).observation().id());
        assertEquals("genre", resultats.get(1).raison());
    }

    /** Image colorée structurée (quatre zones dégradées) ; {@code variante} accentue légèrement la luminosité. */
    private static byte[] motif(boolean different, int variante) throws Exception {
        BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                int r, g, b;
                if (!different) {
                    if (x < 64 && y < 64) { r = 235; g = 215; b = 50; }
                    else if (x >= 64 && y < 64) { r = 30; g = 150; b = 50; }
                    else if (x < 64) { r = 110; g = 50; b = 210; }
                    else { r = 225; g = 100; b = 160; }
                } else {
                    if (x < 64 && y < 64) { r = 25; g = 45; b = 215; }
                    else if (x >= 64 && y < 64) { r = 245; g = 235; b = 225; }
                    else if (x < 64) { r = 15; g = 165; b = 175; }
                    else { r = 250; g = 195; b = 15; }
                }
                int relief = (x + y) / 32 * 10;
                r = Math.max(0, Math.min(255, r + relief - variante));
                g = Math.max(0, Math.min(255, g + relief - variante));
                b = Math.max(0, Math.min(255, b + relief - variante));
                image.setRGB(x, y, (r << 16) | (g << 8) | b);
            }
        }
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "JPEG", sortie);
        return sortie.toByteArray();
    }

    private String publierImage(String auth, byte[] image) {
        String id = UUID.randomUUID().toString();
        observations.publier(auth, id, infos("Sans espèce"), image);
        return id;
    }

    @Test void rapprocheVisuellementLesPhotosSemblables() throws Exception {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String reference = publierImage(auth, motif(false, 0));
        String semblable = publierImage(auth, motif(false, 8));
        String differente = publierImage(auth, motif(true, 0));
        String uniforme = publierImage(auth, photo());

        List<SimilairePublic> resultats = observations.similaires(reference, auth);
        String resume = resultats.stream().map(r -> r.observation().id() + ":" + r.raison()).toList().toString();
        assertTrue(resultats.stream().noneMatch(r -> r.observation().id().equals(differente)), resume);
        assertTrue(resultats.stream().noneMatch(r -> r.observation().id().equals(uniforme)), resume);
        assertTrue(resultats.stream().anyMatch(r -> r.observation().id().equals(semblable)
                && "image".equals(r.raison())), resume);
    }
}
