package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Point d'entrée de santé /api/etat, utilisé par l'application pour tester le serveur.
 */
@RestController
public class EtatControleur {
    private final ObservationRepository observations;
    private final String identifiant = UUID.randomUUID().toString();

    public EtatControleur(ObservationRepository observations) {
        this.observations = observations;
    }

    @GetMapping("/api/etat")
    public EtatServeur etat() {
        return new EtatServeur("flore-partage", 1, "disponible", identifiant, observations.count());
    }
}
