package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des jetons FCM des appareils. */
public interface JetonFcmRepository extends JpaRepository<JetonFcm, UUID> {
    List<JetonFcm> findByUtilisateurId(UUID utilisateurId);
    Optional<JetonFcm> findByToken(String token);
    void deleteByToken(String token);
}
