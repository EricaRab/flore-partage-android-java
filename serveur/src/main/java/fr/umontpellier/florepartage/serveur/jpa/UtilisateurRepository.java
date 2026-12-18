package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dépôt Spring Data des comptes. */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, UUID> {
    Optional<Utilisateur> findByEmail(String email);
    Optional<Utilisateur> findByPseudo(String pseudo);
    List<Utilisateur> findByPseudoContainingIgnoreCaseOrderByPseudoAsc(String texte);
    boolean existsByEmail(String email);
    boolean existsByPseudo(String pseudo);
}
