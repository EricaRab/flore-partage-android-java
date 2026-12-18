package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée REST de calcul d'itinéraire entre deux positions.
 */
@RestController
public class ItineraireControleur {
    private final ItineraireClient client;
    public ItineraireControleur(ItineraireClient client) { this.client = client; }

    @GetMapping("/api/itineraire")
    public ResponseEntity<ItinerairePublic> calculer(
            @RequestParam("departLatitude") double departLatitude,
            @RequestParam("departLongitude") double departLongitude,
            @RequestParam("arriveeLatitude") double arriveeLatitude,
            @RequestParam("arriveeLongitude") double arriveeLongitude) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(client.calculer(departLatitude, departLongitude, arriveeLatitude, arriveeLongitude));
    }
}
