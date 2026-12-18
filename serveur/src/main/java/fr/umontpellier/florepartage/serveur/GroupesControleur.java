package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Points d'entrée REST de création, liste, adhésion et fil des groupes.
 */
@RestController
public class GroupesControleur {
    private final GroupesService groupes;
    public GroupesControleur(GroupesService groupes) { this.groupes = groupes; }
    public record DemandeGroupe(String nom) { }
    public record GroupesPublics(List<GroupePublic> groupes) { }
    public record PublicationsGroupe(List<ObservationPublique> observations) { }

    @PostMapping("/api/groupes")
    public ResponseEntity<GroupePublic> creer(
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestBody DemandeGroupe demande) {
        GroupePublic groupe = groupes.creer(autorisation, demande == null ? null : demande.nom());
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(groupe);
    }

    @GetMapping("/api/groupes")
    public ResponseEntity<GroupesPublics> lister(
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new GroupesPublics(groupes.lister(autorisation)));
    }

    @PostMapping("/api/groupes/{id}/membres")
    public ResponseEntity<GroupePublic> rejoindre(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(groupes.rejoindre(autorisation, id));
    }

    @GetMapping("/api/groupes/{id}/observations")
    public ResponseEntity<PublicationsGroupe> publications(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new PublicationsGroupe(groupes.publications(autorisation, id)));
    }
}
