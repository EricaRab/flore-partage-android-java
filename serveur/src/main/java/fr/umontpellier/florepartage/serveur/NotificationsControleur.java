package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Notifications du compte connecté : publications des membres suivis et des
 * lieux ou plantes suivis.
 */
@RestController
public class NotificationsControleur {
    private final NotificationsService notifications;

    public NotificationsControleur(NotificationsService notifications) {
        this.notifications = notifications;
    }

    public record DemandeAbonnement(String lieu, String plante) { }

    @PostMapping("/api/notifications/abonnements")
    public ResponseEntity<Void> abonnement(
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestBody DemandeAbonnement demande) {
        notifications.enregistrerAbonnement(autorisation,
                demande == null ? null : demande.lieu(),
                demande == null ? null : demande.plante());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/notifications")
    public ResponseEntity<Notifications> lister(
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(notifications.lister(autorisation));
    }

    @PostMapping("/api/notifications/lues")
    public ResponseEntity<Void> marquerLues(
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        notifications.marquerLues(autorisation);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
