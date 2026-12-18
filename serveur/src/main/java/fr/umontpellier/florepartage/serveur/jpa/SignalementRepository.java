package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Dépôt Spring Data des signalements. */
public interface SignalementRepository extends JpaRepository<Signalement, UUID> {
    List<Signalement> findByObservationId(UUID observationId);
    boolean existsByObservationIdAndDeviceId(UUID observationId, String deviceId);
    void deleteByObservationId(UUID observationId);
}
