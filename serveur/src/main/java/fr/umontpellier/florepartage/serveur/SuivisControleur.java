package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Points d'entrée REST du réseau social : annuaire des membres, fiche publique,
 * abonnements et abonnés.
 */
@RestController
public class SuivisControleur {
    public record Annuaire(List<ProfilPublic> comptes) { }
    public record Abonnes(List<AuteurPublic> comptes) { }
    private final SuivisService suivis;

    public SuivisControleur(SuivisService suivis) {
        this.suivis = suivis;
    }

    @GetMapping("/api/comptes")
    public ResponseEntity<Annuaire> rechercher(
            @RequestParam(value = "recherche", required = false) String recherche,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Annuaire(suivis.rechercher(recherche, autorisation)));
    }

    @GetMapping("/api/comptes/{id}")
    public ResponseEntity<ProfilPublic> profil(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(suivis.profil(id, autorisation));
    }

    @PostMapping("/api/comptes/{id}/suivre")
    public ResponseEntity<ProfilPublic> suivre(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(suivis.suivre(autorisation, id));
    }

    @DeleteMapping("/api/comptes/{id}/suivre")
    public ResponseEntity<ProfilPublic> nePlusSuivre(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(suivis.nePlusSuivre(autorisation, id));
    }

    @GetMapping("/api/comptes/{id}/abonnes")
    public ResponseEntity<Abonnes> abonnes(@PathVariable("id") String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Abonnes(suivis.abonnes(id)));
    }

    @GetMapping("/api/comptes/{id}/abonnements")
    public ResponseEntity<Abonnes> abonnements(@PathVariable("id") String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Abonnes(suivis.abonnements(id)));
    }
}
