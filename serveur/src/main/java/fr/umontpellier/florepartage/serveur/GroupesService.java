package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.AdhesionGroupe;
import fr.umontpellier.florepartage.serveur.jpa.AdhesionGroupeRepository;
import fr.umontpellier.florepartage.serveur.jpa.Groupe;
import fr.umontpellier.florepartage.serveur.jpa.GroupeRepository;
import fr.umontpellier.florepartage.serveur.jpa.Observation;
import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Création et adhésion aux groupes, contrôle d'appartenance et lecture des publications réservées.
 * Le stockage passe par JPA (PostgreSQL) : tables groups et group_memberships.
 */
@Service
public class GroupesService {
    private final GroupeRepository groupes;
    private final AdhesionGroupeRepository adhesions;
    private final ObservationRepository observations;
    private final UtilisateurRepository utilisateurs;
    private final ComptesService comptes;

    public GroupesService(GroupeRepository groupes, AdhesionGroupeRepository adhesions,
                          ObservationRepository observations, UtilisateurRepository utilisateurs,
                          ComptesService comptes) {
        this.groupes = groupes;
        this.adhesions = adhesions;
        this.observations = observations;
        this.utilisateurs = utilisateurs;
        this.comptes = comptes;
    }

    /** Crée un groupe dont le compte connecté est propriétaire et membre. */
    @Transactional
    public GroupePublic creer(String autorisation, String nomSaisi) {
        ProfilCompte createur = comptes.exigerCompte(autorisation);
        String nom = nomSaisi == null ? "" : nomSaisi.trim();
        if (nom.isEmpty() || nom.length() > 80)
            throw new ErreurApi(400, "Le nom du groupe doit contenir entre 1 et 80 caractères.");
        Utilisateur proprietaire = utilisateurs.getReferenceById(UUID.fromString(createur.id()));
        Groupe groupe = groupes.save(new Groupe(nom, proprietaire));
        adhesions.save(new AdhesionGroupe(groupe, proprietaire));
        return groupePublic(groupe, createur.id());
    }

    @Transactional(readOnly = true)
    public List<GroupePublic> lister(String autorisation) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        return groupes.findAll().stream()
                .sorted(Comparator.comparing(Groupe::getName).thenComparing(g -> g.getId().toString()))
                .map(groupe -> groupePublic(groupe, compte.id()))
                .toList();
    }

    @Transactional
    public GroupePublic rejoindre(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        Groupe groupe = exigerGroupe(id);
        UUID compteId = UUID.fromString(compte.id());
        if (!adhesions.existsByGroupIdAndUtilisateurId(id, compteId)) {
            adhesions.save(new AdhesionGroupe(groupe, utilisateurs.getReferenceById(compteId)));
        }
        return groupePublic(groupe, compte.id());
    }

    @Transactional(readOnly = true)
    public void exigerMembre(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        exigerMembreCompte(idSaisi, compte.id());
    }

    @Transactional(readOnly = true)
    public void exigerMembreCompte(String idSaisi, String compteId) {
        UUID id = identifiant(idSaisi);
        exigerGroupe(id);
        if (!adhesions.existsByGroupIdAndUtilisateurId(id, UUID.fromString(compteId)))
            throw new ErreurApi(403, "Cette publication est réservée aux membres du groupe.");
    }

    /** Liste les publications réservées à un groupe pour ses membres. */
    @Transactional(readOnly = true)
    public List<ObservationPublique> publications(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        exigerGroupe(id);
        if (!adhesions.existsByGroupIdAndUtilisateurId(id, UUID.fromString(compte.id())))
            throw new ErreurApi(403, "Cette publication est réservée aux membres du groupe.");
        return observations.findByGroupId(id).stream()
                .sorted(Comparator.comparing(Observation::getPublishedAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(observation -> observation.getId().toString()))
                .map(MapperObservations::publique)
                .toList();
    }

    @Transactional(readOnly = true)
    public Set<String> groupesDe(String compteId) {
        return adhesions.findByUtilisateurId(UUID.fromString(compteId)).stream()
                .map(adhesion -> adhesion.getGroup().getId().toString())
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public String nom(String idSaisi) {
        return exigerGroupe(identifiant(idSaisi)).getName();
    }

    private GroupePublic groupePublic(Groupe groupe, String compteId) {
        Utilisateur proprietaire = groupe.getOwner();
        boolean membre = adhesions.existsByGroupIdAndUtilisateurId(groupe.getId(), UUID.fromString(compteId));
        long nombreMembres = adhesions.countByGroupId(groupe.getId());
        return new GroupePublic(groupe.getId().toString(), groupe.getName(),
                proprietaire.getId().toString(), proprietaire.getPseudo(), membre, nombreMembres);
    }

    private Groupe exigerGroupe(UUID id) {
        return groupes.findById(id).orElseThrow(() -> new ErreurApi(404, "Ce groupe est introuvable."));
    }

    private UUID identifiant(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant du groupe est invalide.");
        }
    }
}
