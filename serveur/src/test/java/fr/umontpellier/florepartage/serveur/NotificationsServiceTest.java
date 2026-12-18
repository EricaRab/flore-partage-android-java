package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class NotificationsServiceTest extends SupportTest {
    @Autowired private NotificationsService notifications;
    @Autowired private ObservationsService observations;
    @Autowired private ComptesService comptes;

    private static byte[] photo() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "JPEG", sortie);
        return sortie.toByteArray();
    }

    private static DemandeObservation infos(String nom, String lieu) {
        return new DemandeObservation(nom, lieu, "", "2026-11-20", "2026-11-20", 43.63, 3.86, true, "");
    }

    private String inscrire(String pseudo, String courriel) throws Exception {
        return "Bearer " + comptes.inscrire(pseudo, courriel, "MotDePasse123!").jeton();
    }

    @Test void notifieUnAbonneAuLieu() throws Exception {
        String alice = inscrire("Alice", "alice@example.test");
        String bob = inscrire("Bob", "bob@example.test");
        notifications.enregistrerAbonnement(bob, "Jardin", "");
        observations.publier(alice, UUID.randomUUID().toString(), infos("Lavande", "Jardin des plantes"), photo());
        assertEquals(1, notifications.lister(bob).notifications().size());
    }

    @Test void notifieUnAbonneALaPlante() throws Exception {
        String alice = inscrire("Alice", "alice@example.test");
        String bob = inscrire("Bob", "bob@example.test");
        notifications.enregistrerAbonnement(bob, "", "lavande");
        observations.publier(alice, UUID.randomUUID().toString(), infos("Lavande vraie", "Campus"), photo());
        assertEquals(1, notifications.lister(bob).notifications().size());
    }

    @Test void ignoreLesAbonnementsQuiNeCorrespondentPas() throws Exception {
        String alice = inscrire("Alice", "alice@example.test");
        String bob = inscrire("Bob", "bob@example.test");
        notifications.enregistrerAbonnement(bob, "Jardin", "Romarin");
        observations.publier(alice, UUID.randomUUID().toString(), infos("Lavande", "Campus"), photo());
        assertEquals(0, notifications.lister(bob).notifications().size());
    }

    @Test void nAbonnePasLAuteurASaProprePublication() throws Exception {
        String alice = inscrire("Alice", "alice@example.test");
        notifications.enregistrerAbonnement(alice, "Jardin", "");
        observations.publier(alice, UUID.randomUUID().toString(), infos("Lavande", "Jardin des plantes"), photo());
        assertEquals(0, notifications.lister(alice).notifications().size());
    }
}
