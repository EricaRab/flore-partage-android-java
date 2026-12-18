package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Enregistrement des jetons FCM d'un compte. Le jeton est fourni par
 * l'application Android au démarrage et à chaque renouvellement.
 */
@RestController
public class FcmControleur {
    public record Jeton(String token) { }
    private final FcmService fcm;

    public FcmControleur(FcmService fcm) {
        this.fcm = fcm;
    }

    @PostMapping("/api/fcm/jetons")
    public ResponseEntity<Void> enregistrer(@RequestBody Jeton jeton,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        fcm.enregistrer(autorisation, jeton == null ? null : jeton.token());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @DeleteMapping("/api/fcm/jetons")
    public ResponseEntity<Void> supprimer(
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestParam("token") String token) {
        fcm.supprimer(autorisation, token);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
