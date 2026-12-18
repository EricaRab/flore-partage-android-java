package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des abonnements de notification (lieu / plante). */
public interface AbonnementNotificationRepository extends JpaRepository<AbonnementNotification, UUID> {
    Optional<AbonnementNotification> findFirstByUtilisateurId(UUID utilisateurId);
}
