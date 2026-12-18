package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

public class GroupesServiceTest extends SupportTest {
    @Autowired private GroupesService groupes;
    @Autowired private ComptesService comptes;

    @Test void creeEtListe() {
        String auth = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        GroupePublic groupe = groupes.creer(auth, "Plantes du campus");
        assertEquals("Plantes du campus", groupe.nom());
        assertTrue(groupe.membre());
        assertEquals(1, groupe.nombreMembres());
        assertEquals(1, groupes.lister(auth).size());
    }

    @Test void rejointUnGroupe() {
        String authAlice = "Bearer " + comptes.inscrire("Alice", "alice@example.test", "MotDePasse123!").jeton();
        String authBob = "Bearer " + comptes.inscrire("Bob", "bob@example.test", "MotDePasse123!").jeton();
        GroupePublic groupe = groupes.creer(authAlice, "Botanistes");
        assertEquals(1, groupe.nombreMembres());
        groupes.rejoindre(authBob, groupe.id());
        GroupePublic relu = groupes.lister(authBob).get(0);
        assertTrue(relu.membre());
        assertEquals(2, relu.nombreMembres());
        assertDoesNotThrow(() -> groupes.exigerMembre(authBob, groupe.id()));
    }
}
