package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des abonnements entre membres. */
public interface SuiviRepository extends JpaRepository<Suivi, UUID> {
    List<Suivi> findByFollowerId(UUID followerId);
    List<Suivi> findByFollowedId(UUID followedId);
    Optional<Suivi> findByFollowerIdAndFollowedId(UUID followerId, UUID followedId);
    boolean existsByFollowerIdAndFollowedId(UUID followerId, UUID followedId);
    long countByFollowedId(UUID followedId);
}
