package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.JetonFcm;
import fr.umontpellier.florepartage.serveur.jpa.JetonFcmRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

public class FcmServiceTest extends SupportTest {
    @Autowired private FcmService fcm;
    @Autowired private ComptesService comptes;
    @Autowired private JetonFcmRepository jetons;

    private record Membre(String id, String auth) { }

    private Membre inscrire(String pseudo) {
        SessionCompte session = comptes.inscrire(pseudo, pseudo.toLowerCase() + "@example.test", "MotDePasse123!");
        return new Membre(session.compte().id(), "Bearer " + session.jeton());
    }

    @Test void enregistreLeJetonDuCompte() {
        Membre alice = inscrire("Alice");
        fcm.enregistrer(alice.auth(), "  jeton-appareil-alice  ");
        JetonFcm jeton = jetons.findByToken("jeton-appareil-alice").orElseThrow();
        assertEquals(alice.id(), jeton.getUtilisateur().getId().toString());
    }

    @Test void reattribueUnJetonPartage() {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob");
        fcm.enregistrer(alice.auth(), "jeton-commun");
        fcm.enregistrer(bob.auth(), "jeton-commun");
        assertEquals(1, jetons.count());
        assertEquals(bob.id(), jetons.findByToken("jeton-commun").orElseThrow()
                .getUtilisateur().getId().toString());
    }

    @Test void refuseUnJetonVide() {
        Membre alice = inscrire("Alice");
        assertThrows(ErreurApi.class, () -> fcm.enregistrer(alice.auth(), "   "));
        assertThrows(ErreurApi.class, () -> fcm.enregistrer(alice.auth(), null));
        assertEquals(0, jetons.count());
    }

    @Test void exigeUneSession() {
        assertThrows(ErreurApi.class, () -> fcm.enregistrer(null, "jeton"));
        assertEquals(0, jetons.count());
    }

    @Test void supprimeSeulementLeJetonDuCompte() {
        Membre alice = inscrire("Alice"), bob = inscrire("Bob");
        fcm.enregistrer(alice.auth(), "jeton-alice");
        fcm.enregistrer(bob.auth(), "jeton-bob");
        fcm.supprimer(bob.auth(), "jeton-alice"); // appartient à Alice : ignoré
        assertTrue(jetons.findByToken("jeton-alice").isPresent());
        fcm.supprimer(alice.auth(), "jeton-alice");
        assertTrue(jetons.findByToken("jeton-alice").isEmpty());
        assertTrue(jetons.findByToken("jeton-bob").isPresent());
    }
}
