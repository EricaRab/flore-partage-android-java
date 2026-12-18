package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Points d'entrée REST pour associer ou retirer une espèce déclarée.
 */
@RestController
public class EspecesControleur {
    private final EspecesService especes;
    public record Demande(String identifiant) { }
    public EspecesControleur(EspecesService especes) { this.especes = especes; }

    @PutMapping("/api/observations/{id}/espece")
    public ResponseEntity<EspeceDeclaree> associer(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation, @RequestBody Demande demande) {
        EspecesService.Association resultat = especes.associer(autorisation, id, demande == null ? null : demande.identifiant());
        return ResponseEntity.status(resultat.creee() ? 201 : 200).cacheControl(CacheControl.noStore()).body(resultat.espece());
    }
    @DeleteMapping("/api/observations/{id}/espece")
    public ResponseEntity<Void> retirer(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        especes.retirer(autorisation, id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
