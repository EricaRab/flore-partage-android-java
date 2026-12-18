package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Points d'entrée REST d'inscription, connexion, profil et déconnexion.
 */
@RestController
public class ComptesControleur {
    public record Inscription(String pseudo, String courriel, String motDePasse) { }
    public record Connexion(String courriel, String motDePasse) { }
    private final ComptesService comptes;

    public ComptesControleur(ComptesService comptes) {
        this.comptes = comptes;
    }

    @PostMapping("/api/comptes")
    public ResponseEntity<SessionCompte> inscrire(@RequestBody Inscription demande) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore())
                .body(comptes.inscrire(demande.pseudo(), demande.courriel(), demande.motDePasse()));
    }

    @PostMapping("/api/session")
    public ResponseEntity<SessionCompte> connecter(@RequestBody Connexion demande) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(comptes.connecter(demande.courriel(), demande.motDePasse()));
    }

    @GetMapping("/api/compte")
    public ResponseEntity<ProfilCompte> profil(@RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(comptes.exigerCompte(autorisation));
    }

    @DeleteMapping("/api/session")
    public ResponseEntity<Void> deconnecter(@RequestHeader(value = "Authorization", required = false) String autorisation) {
        comptes.deconnecter(autorisation);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
