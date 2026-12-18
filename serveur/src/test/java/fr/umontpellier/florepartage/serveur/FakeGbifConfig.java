package fr.umontpellier.florepartage.serveur;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;

/** Remplace le client GBIF par une version figée pour les tests d'espèces et de similarité. */
@TestConfiguration
public class FakeGbifConfig {
    @Bean
    @Primary
    public GbifClient gbifClient() {
        return new GbifClient(Clock.systemUTC()) {
            @Override public FicheBotanique parIdentifiant(String identifiant) {
                return switch (identifiant) {
                    case "2878688" -> fiche("2878688", "Quercus robur L.", "Quercus", "2877951", "Fagaceae");
                    case "2878241" -> fiche("2878241", "Quercus petraea (Matt.) Liebl.", "Quercus", "2877951", "Fagaceae");
                    default -> throw new ErreurApi(404, "Taxon inconnu");
                };
            }
        };
    }

    private static FicheBotanique fiche(String id, String nom, String genre, String genreId, String famille) {
        return new FicheBotanique(id, "EXACT", id, nom, "SPECIES", "ACCEPTED", false,
                id, nom, "SPECIES", "Plantae", famille, genre, genreId, 0L, GbifClient.REFERENTIEL);
    }
}
