package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import fr.umontpellier.florepartage.serveur.jpa.Suivi;
import fr.umontpellier.florepartage.serveur.jpa.SuiviRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Réseau social : suivre un membre, afficher son profil public, lister ses
 * abonnés et ses abonnements, et rechercher un pseudo.
 */
@Service
public class SuivisService {
    private static final int MAX_RECHERCHE = 30;
    private final SuiviRepository suivis;
    private final UtilisateurRepository utilisateurs;
    private final ObservationRepository observations;
    private final ComptesService comptes;

    public SuivisService(SuiviRepository suivis, UtilisateurRepository utilisateurs,
                         ObservationRepository observations, ComptesService comptes) {
        this.suivis = suivis;
        this.utilisateurs = utilisateurs;
        this.observations = observations;
        this.comptes = comptes;
    }

    @Transactional(readOnly = true)
    public ProfilPublic profil(String idSaisi, String autorisation) {
        Utilisateur cible = utilisateur(idSaisi);
        return profil(cible, comptes.compteEventuel(autorisation));
    }

    /** Suivre un membre. L'opération est idempotente : suivre deux fois ne crée pas de doublon. */
    @Transactional
    public ProfilPublic suivre(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID moi = UUID.fromString(compte.id());
        UUID cible = identifiant(idSaisi);
        if (moi.equals(cible)) throw new ErreurApi(400, "Vous ne pouvez pas vous suivre vous-même.");
        Utilisateur utilisateur = utilisateurs.findById(cible)
                .orElseThrow(() -> new ErreurApi(404, "Ce compte est introuvable."));
        if (!suivis.existsByFollowerIdAndFollowedId(moi, cible)) {
            suivis.save(new Suivi(utilisateurs.getReferenceById(moi), utilisateur));
        }
        return profil(utilisateur, moi);
    }

    /** Arrêter de suivre un membre. Sans abonnement existant, la réponse reste identique. */
    @Transactional
    public ProfilPublic nePlusSuivre(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID moi = UUID.fromString(compte.id());
        UUID cible = identifiant(idSaisi);
        Utilisateur utilisateur = utilisateurs.findById(cible)
                .orElseThrow(() -> new ErreurApi(404, "Ce compte est introuvable."));
        suivis.findByFollowerIdAndFollowedId(moi, cible).ifPresent(suivis::delete);
        return profil(utilisateur, moi);
    }

    @Transactional(readOnly = true)
    public List<AuteurPublic> abonnes(String idSaisi) {
        Utilisateur cible = utilisateur(idSaisi);
        return suivis.findByFollowedId(cible.getId()).stream()
                .map(Suivi::getFollower)
                .map(u -> new AuteurPublic(u.getId().toString(), u.getPseudo()))
                .sorted(Comparator.comparing(AuteurPublic::pseudo, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AuteurPublic> abonnements(String idSaisi) {
        Utilisateur cible = utilisateur(idSaisi);
        return suivis.findByFollowerId(cible.getId()).stream()
                .map(Suivi::getFollowed)
                .map(u -> new AuteurPublic(u.getId().toString(), u.getPseudo()))
                .sorted(Comparator.comparing(AuteurPublic::pseudo, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Annuaire des membres. Sans texte, renvoie les premiers pseudos ; avec un
     * texte, les pseudos qui le contiennent (insensible à la casse).
     */
    @Transactional(readOnly = true)
    public List<ProfilPublic> rechercher(String texte, String autorisation) {
        String recherche = texte == null ? "" : texte.trim();
        if (recherche.length() > 50) throw new ErreurApi(400, "La recherche est trop longue.");
        List<Utilisateur> trouves = recherche.isEmpty()
                ? utilisateurs.findAll(Sort.by("pseudo"))
                : utilisateurs.findByPseudoContainingIgnoreCaseOrderByPseudoAsc(recherche);
        UUID moi = comptes.compteEventuel(autorisation);
        Set<UUID> dejaSuivis = moi == null ? Set.of() : suivis.findByFollowerId(moi).stream()
                .map(suivi -> suivi.getFollowed().getId())
                .collect(Collectors.toSet());
        return trouves.stream().limit(MAX_RECHERCHE).map(utilisateur -> {
            UUID id = utilisateur.getId();
            return new ProfilPublic(id.toString(), utilisateur.getPseudo(),
                    suivis.countByFollowedId(id), suivis.findByFollowerId(id).size(),
                    observations.countByAuthorIdAndVisibility(id, "public"),
                    dejaSuivis.contains(id), id.equals(moi));
        }).toList();
    }

    private ProfilPublic profil(Utilisateur cible, UUID moi) {
        UUID id = cible.getId();
        boolean suivi = moi != null && !moi.equals(id) && suivis.existsByFollowerIdAndFollowedId(moi, id);
        return new ProfilPublic(id.toString(), cible.getPseudo(),
                suivis.countByFollowedId(id), suivis.findByFollowerId(id).size(),
                observations.countByAuthorIdAndVisibility(id, "public"),
                suivi, id.equals(moi));
    }

    private Utilisateur utilisateur(String idSaisi) {
        return utilisateurs.findById(identifiant(idSaisi))
                .orElseThrow(() -> new ErreurApi(404, "Ce compte est introuvable."));
    }

    private UUID identifiant(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant de compte est invalide.");
        }
    }
}
