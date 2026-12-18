package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.Commentaire;
import fr.umontpellier.florepartage.serveur.jpa.CommentaireRepository;
import fr.umontpellier.florepartage.serveur.jpa.Like;
import fr.umontpellier.florepartage.serveur.jpa.LikeRepository;
import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import fr.umontpellier.florepartage.serveur.jpa.SignalementRepository;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Gestion des likes liés au compte connecté (ou à l'appareil en mode anonyme),
 * des signalements et des commentaires.
 * Le stockage passe par JPA (PostgreSQL) : tables likes, comments et reports.
 */
@Service
public class InteractionsService {
    private static final Set<String> MOTIFS = Set.of("contenu_choquant", "spam", "mauvaise_identification", "autre");
    private final LikeRepository likes;
    private final CommentaireRepository commentaires;
    private final SignalementRepository signalements;
    private final ObservationRepository observationsRepo;
    private final UtilisateurRepository utilisateurs;
    private final ObservationsService observations;
    private final ComptesService comptes;
    public record Signalement(boolean cree) { }

    public InteractionsService(LikeRepository likes, CommentaireRepository commentaires,
                               SignalementRepository signalements, ObservationRepository observationsRepo,
                               UtilisateurRepository utilisateurs, ObservationsService observations,
                               ComptesService comptes) {
        this.likes = likes;
        this.commentaires = commentaires;
        this.signalements = signalements;
        this.observationsRepo = observationsRepo;
        this.utilisateurs = utilisateurs;
        this.observations = observations;
        this.comptes = comptes;
    }

    @Transactional(readOnly = true)
    public LikesPublics likes(String idSaisi) { return likes(idSaisi, null); }

    @Transactional(readOnly = true)
    public LikesPublics likes(String idSaisi, String autorisation) {
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        return etat(id, comptes.compteEventuel(autorisation));
    }

    @Transactional
    public LikesPublics aimer(String idSaisi, String appareilSaisi) { return aimer(idSaisi, null, appareilSaisi); }

    @Transactional
    public LikesPublics aimer(String idSaisi, String autorisation, String appareilSaisi) {
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        UUID compte = comptes.compteEventuel(autorisation);
        if (compte != null) {
            if (likes.findByObservationIdAndUtilisateurId(id, compte).isEmpty()) {
                likes.save(new Like(observationsRepo.getReferenceById(id),
                        utilisateurs.getReferenceById(compte), null));
            }
        } else {
            String appareil = appareil(appareilSaisi);
            if (likes.findByObservationIdAndDeviceId(id, appareil).isEmpty()) {
                likes.save(new Like(observationsRepo.getReferenceById(id), null, appareil));
            }
        }
        return etat(id, compte);
    }

    @Transactional
    public LikesPublics retirerAime(String idSaisi, String appareilSaisi) { return retirerAime(idSaisi, null, appareilSaisi); }

    @Transactional
    public LikesPublics retirerAime(String idSaisi, String autorisation, String appareilSaisi) {
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        UUID compte = comptes.compteEventuel(autorisation);
        if (compte != null) {
            likes.findByObservationIdAndUtilisateurId(id, compte).ifPresent(likes::delete);
        } else {
            likes.findByObservationIdAndDeviceId(id, appareil(appareilSaisi)).ifPresent(likes::delete);
        }
        return etat(id, compte);
    }

    private LikesPublics etat(UUID id, UUID compte) {
        boolean aime = compte != null && likes.findByObservationIdAndUtilisateurId(id, compte).isPresent();
        return new LikesPublics(likes.countByObservationId(id), aime);
    }

    @Transactional
    public Signalement signaler(String idSaisi, String appareilSaisi, String motif) {
        return signaler(idSaisi, null, appareilSaisi, motif);
    }

    @Transactional
    public Signalement signaler(String idSaisi, String autorisation, String appareilSaisi, String motif) {
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        String appareil = appareil(appareilSaisi);
        if (motif == null || !MOTIFS.contains(motif)) {
            throw new ErreurApi(400, "Le motif du signalement est invalide.");
        }
        if (signalements.existsByObservationIdAndDeviceId(id, appareil)) return new Signalement(false);
        signalements.save(new fr.umontpellier.florepartage.serveur.jpa.Signalement(
                observationsRepo.getReferenceById(id), null, appareil, motif));
        return new Signalement(true);
    }

    @Transactional(readOnly = true)
    public List<CommentairePublic> commentaires(String idSaisi) { return commentaires(idSaisi, null); }

    @Transactional(readOnly = true)
    public List<CommentairePublic> commentaires(String idSaisi, String autorisation) {
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        return commentaires.findByObservationIdOrderByCreatedAtAsc(id).stream()
                .map(this::lireCommentaire)
                .toList();
    }

    @Transactional
    public CommentairePublic commenter(String autorisation, String appareilSaisi, String idSaisi, String texteSaisi) {
        UUID compte = comptes.compteEventuel(autorisation);
        observations.chercher(idSaisi, autorisation);
        UUID id = identifiant(idSaisi);
        String texte = validerTexte(texteSaisi);
        Commentaire commentaire;
        if (compte != null) {
            commentaire = commentaires.save(new Commentaire(
                    observationsRepo.getReferenceById(id), utilisateurs.getReferenceById(compte), texte));
        } else {
            commentaire = commentaires.save(new Commentaire(
                    observationsRepo.getReferenceById(id), appareil(appareilSaisi), texte));
        }
        return lireCommentaire(commentaire);
    }

    private CommentairePublic lireCommentaire(Commentaire commentaire) {
        String pseudo = commentaire.getAuthor() == null ? "Anonyme" : commentaire.getAuthor().getPseudo();
        return new CommentairePublic(commentaire.getId().toString(), pseudo,
                commentaire.getText(), commentaire.getCreatedAt().toEpochMilli());
    }

    private UUID identifiant(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant de publication est invalide.");
        }
    }

    private String appareil(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return valeur;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant de l’appareil est invalide.");
        }
    }

    private String validerTexte(String valeur) {
        String texte = valeur == null ? "" : valeur.trim();
        if (texte.isEmpty()) throw new ErreurApi(400, "Écrivez un commentaire.");
        if (texte.length() > 500) throw new ErreurApi(400, "Le commentaire ne doit pas dépasser 500 caractères.");
        for (int i = 0; i < texte.length(); i++) {
            char caractere = texte.charAt(i);
            if (caractere < 0x20 && caractere != '\n' && caractere != '\r' && caractere != '\t') {
                throw new ErreurApi(400, "Le commentaire contient un caractère non autorisé.");
            }
        }
        return texte;
    }
}
