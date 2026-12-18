package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Points d'entrée REST des likes, signalements et commentaires.
 */
@RestController
public class InteractionsControleur {
    private final InteractionsService interactions;
    public InteractionsControleur(InteractionsService interactions) { this.interactions = interactions; }

    public record DemandeLike(String appareil) { }
    public record DemandeSignalement(String appareil, String motif) { }
    public record DemandeCommentaire(String texte, String appareil) { }
    public record CommentairesPublics(List<CommentairePublic> commentaires) { }

    @GetMapping("/api/observations/{id}/likes")
    public ResponseEntity<LikesPublics> likes(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(interactions.likes(id, autorisation));
    }

    @PutMapping("/api/observations/{id}/like")
    public ResponseEntity<LikesPublics> aimer(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestBody DemandeLike demande) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(interactions.aimer(id, autorisation, demande == null ? null : demande.appareil()));
    }

    @DeleteMapping("/api/observations/{id}/like")
    public ResponseEntity<LikesPublics> retirerAime(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestParam("appareil") String appareil) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(interactions.retirerAime(id, autorisation, appareil));
    }

    @PostMapping("/api/observations/{id}/signalements")
    public ResponseEntity<Void> signaler(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestBody DemandeSignalement demande) {
        interactions.signaler(id, autorisation, demande == null ? null : demande.appareil(),
                demande == null ? null : demande.motif());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/observations/{id}/commentaires")
    public ResponseEntity<CommentairesPublics> commentaires(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CommentairesPublics(interactions.commentaires(id, autorisation)));
    }

    @PostMapping("/api/observations/{id}/commentaires")
    public ResponseEntity<CommentairePublic> commenter(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestBody DemandeCommentaire demande) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore())
                .body(interactions.commenter(autorisation, demande == null ? null : demande.appareil(),
                        id, demande == null ? null : demande.texte()));
    }
}
