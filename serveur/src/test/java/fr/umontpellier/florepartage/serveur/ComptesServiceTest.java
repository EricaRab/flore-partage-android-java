package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

public class ComptesServiceTest extends SupportTest {
    @Autowired private ComptesService comptes;

    @Test void inscritEtConnecte() {
        SessionCompte session = comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!");
        assertNotNull(session.jeton());
        assertEquals("Alice", session.compte().pseudo());
        SessionCompte relance = comptes.connecter("alice@example.test", "MotDePasse123!");
        assertEquals("alice@example.test", relance.compte().courriel());
        ProfilCompte profil = comptes.exigerCompte("Bearer " + session.jeton());
        assertEquals("alice@example.test", profil.courriel());
    }

    @Test void refuseDoublonCourriel() {
        comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!");
        ErreurApi erreur = assertThrows(ErreurApi.class,
                () -> comptes.inscrire("Bob", "alice@example.test", "AutreMotDePasse1!"));
        assertEquals(409, erreur.getStatut());
    }

    @Test void refuseMauvaisMotDePasse() {
        comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!");
        assertThrows(ErreurApi.class, () -> comptes.connecter("alice@example.test", "mauvais"));
    }

    @Test void deconnecteInvalideLaSession() {
        SessionCompte session = comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!");
        String jeton = "Bearer " + session.jeton();
        comptes.deconnecter(jeton);
        assertThrows(ErreurApi.class, () -> comptes.exigerCompte(jeton));
    }
}
