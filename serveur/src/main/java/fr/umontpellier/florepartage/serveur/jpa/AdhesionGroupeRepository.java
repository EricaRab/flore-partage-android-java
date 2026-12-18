package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des adhésions aux groupes. */
public interface AdhesionGroupeRepository extends JpaRepository<AdhesionGroupe, UUID> {
    List<AdhesionGroupe> findByGroupId(UUID groupId);
    List<AdhesionGroupe> findByUtilisateurId(UUID utilisateurId);
    Optional<AdhesionGroupe> findByGroupIdAndUtilisateurId(UUID groupId, UUID utilisateurId);
    boolean existsByGroupIdAndUtilisateurId(UUID groupId, UUID utilisateurId);
    long countByGroupId(UUID groupId);
}
