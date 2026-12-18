package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des sessions de connexion (clé : empreinte SHA-256 du jeton). */
public interface SessionConnexionRepository extends JpaRepository<SessionConnexion, String> {
}
