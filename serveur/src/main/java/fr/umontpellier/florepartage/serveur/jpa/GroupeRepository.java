package fr.umontpellier.florepartage.serveur.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Dépôt Spring Data des groupes. */
public interface GroupeRepository extends JpaRepository<Groupe, UUID> {
}
