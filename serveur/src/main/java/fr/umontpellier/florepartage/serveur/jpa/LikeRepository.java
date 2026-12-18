package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des likes. */
public interface LikeRepository extends JpaRepository<Like, UUID> {
    List<Like> findByObservationId(UUID observationId);
    Optional<Like> findByObservationIdAndUtilisateurId(UUID observationId, UUID utilisateurId);
    Optional<Like> findByObservationIdAndDeviceId(UUID observationId, String deviceId);
    long countByObservationId(UUID observationId);
    void deleteByObservationId(UUID observationId);
}
