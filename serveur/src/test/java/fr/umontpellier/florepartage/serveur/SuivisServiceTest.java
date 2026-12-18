package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class SuivisServiceTest extends SupportTest {
    @Autowired private SuivisService suivis;
    @Autowired private NotificationsService notifications;
    @Autowired private ObservationsService observations;
    @Autowired private GroupesService groupes;
    @Autowired private ComptesService comptes;

    private record Membre(String id, String auth) { }

    private Membre inscrire(String pseudo) {
        SessionCompte session = comptes.inscrire(pseudo, pseudo.toLowerCase() + "@example.test", "MotDePasse123!");
        return new Membre(session.compte().id(), "Bearer " + session.jeton());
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

    @Test void suitPuisArreteDeSuivre() {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob");
        ProfilPublic profil = suivis.suivre(alice.auth(), bob.id());
        assertTrue(profil.suivi());
        assertEquals(1, profil.abonnes());
        assertEquals(1, suivis.suivre(alice.auth(), bob.id()).abonnes()); // idempotent
        assertEquals("Bob", suivis.abonnements(alice.id()).get(0).pseudo());
        assertEquals("Alice", suivis.abonnes(bob.id()).get(0).pseudo());
        assertTrue(suivis.profil(bob.id(), alice.auth()).suivi());
        assertFalse(suivis.profil(bob.id(), null).suivi());
        ProfilPublic apres = suivis.nePlusSuivre(alice.auth(), bob.id());
        assertFalse(apres.suivi());
        assertEquals(0, apres.abonnes());
        assertEquals(0, suivis.nePlusSuivre(alice.auth(), bob.id()).abonnes()); // idempotent
    }

    @Test void refuseDeSeSuivre() {
        Membre alice = inscrire("Alice");
        assertThrows(ErreurApi.class, () -> suivis.suivre(alice.auth(), alice.id()));
        assertEquals(0, suivis.profil(alice.id(), alice.auth()).abonnes());
    }

    @Test void rechercheUnPseudo() {
        Membre alice = inscrire("Alice"), camille = inscrire("Camille");
        List<ProfilPublic> trouves = suivis.rechercher("cam", alice.auth());
        assertEquals(1, trouves.size());
        assertEquals("Camille", trouves.get(0).pseudo());
        assertFalse(trouves.get(0).suivi());
        suivis.suivre(alice.auth(), camille.id());
        assertTrue(suivis.rechercher("CAM", alice.auth()).get(0).suivi());
    }

    @Test void notifieLesAbonnesDunePublication() throws Exception {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob"), carol = inscrire("Carol");
        suivis.suivre(bob.auth(), alice.id());
        String id = UUID.randomUUID().toString();
        observations.publier(alice.auth(), id, infos(), photo());
        Notifications recues = notifications.lister(bob.auth());
        assertEquals(1, recues.notifications().size());
        assertEquals(1, recues.nonLues());
        NotificationPublique notification = recues.notifications().get(0);
        assertEquals("publication", notification.type());
        assertEquals(id, notification.observationId());
        assertEquals("Alice", notification.acteurPseudo());
        assertEquals("Plante", notification.observationNom());
        assertFalse(notification.lue());
        assertEquals(0, notifications.lister(alice.auth()).notifications().size());
        assertEquals(0, notifications.lister(carol.auth()).notifications().size());
        notifications.marquerLues(bob.auth());
        assertEquals(0, notifications.lister(bob.auth()).nonLues());
        assertTrue(notifications.lister(bob.auth()).notifications().get(0).lue());
    }

    @Test void brouillonNonNotifiePuisPublicationNotifie() throws Exception {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob");
        suivis.suivre(bob.auth(), alice.id());
        String id = UUID.randomUUID().toString();
        observations.publier(alice.auth(), id, infos(), photo(), null, null, true);
        assertEquals(0, notifications.lister(bob.auth()).notifications().size());
        observations.publierBrouillon(alice.auth(), id, null);
        assertEquals(1, notifications.lister(bob.auth()).notifications().size());
    }

    @Test void publicationDeGroupeNotifieSesMembres() throws Exception {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob"), carol = inscrire("Carol");
        suivis.suivre(bob.auth(), alice.id());
        suivis.suivre(carol.auth(), alice.id());
        String groupe = groupes.creer(alice.auth(), "Botanistes").id();
        groupes.rejoindre(bob.auth(), groupe);
        String id = UUID.randomUUID().toString();
        observations.publier(alice.auth(), id, infos(), photo(), null, groupe);

        // Bob est membre du groupe (et suit Alice) : une seule notification.
        Notifications recuesBob = notifications.lister(bob.auth());
        assertEquals(1, recuesBob.notifications().size());
        assertEquals(id, recuesBob.notifications().get(0).observationId());
        assertEquals("Alice", recuesBob.notifications().get(0).acteurPseudo());
        // Carol suit Alice mais n'est pas membre : la publication de groupe reste privée.
        assertEquals(0, notifications.lister(carol.auth()).notifications().size());
        assertEquals(0, notifications.lister(alice.auth()).notifications().size());
    }
}
