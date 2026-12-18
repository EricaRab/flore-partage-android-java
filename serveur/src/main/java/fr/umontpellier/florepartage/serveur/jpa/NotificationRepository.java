package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Dépôt Spring Data des notifications. */
public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByDestinataireIdOrderByCreatedAtDesc(UUID destinataireId);
    long countByDestinataireIdAndReadAtIsNull(UUID destinataireId);
}
