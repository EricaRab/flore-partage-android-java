package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des espèces botaniques. */
public interface EspeceRepository extends JpaRepository<Espece, UUID> {
    Optional<Espece> findByGbifId(String gbifId);
}
