package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée REST pour la consultation d'une fiche botanique GBIF.
 */
@RestController
public class BotaniqueControleur {
    private final GbifClient gbif;
    public BotaniqueControleur(GbifClient gbif) { this.gbif = gbif; }

    @GetMapping("/api/botanique")
    public ResponseEntity<FicheBotanique> chercher(@RequestParam(value = "nom", defaultValue = "") String nom) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(gbif.chercher(nom));
    }
}
