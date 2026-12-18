package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Dépôt Spring Data des observations. */
public interface ObservationRepository extends JpaRepository<Observation, UUID> {
    List<Observation> findByVisibility(String visibility);
    List<Observation> findByVisibilityOrderByPublishedAtDesc(String visibility);
    List<Observation> findByAuthorId(UUID authorId);
    List<Observation> findByAuthorIdAndVisibility(UUID authorId, String visibility);
    List<Observation> findByGroupId(UUID groupId);
    long countByVisibility(String visibility);
    long countByAuthorIdAndVisibility(UUID authorId, String visibility);
}
