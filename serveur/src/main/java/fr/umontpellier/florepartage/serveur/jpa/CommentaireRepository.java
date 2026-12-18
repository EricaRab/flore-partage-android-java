package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Dépôt Spring Data des commentaires. */
public interface CommentaireRepository extends JpaRepository<Commentaire, UUID> {
    List<Commentaire> findByObservationIdOrderByCreatedAtAsc(UUID observationId);
}
