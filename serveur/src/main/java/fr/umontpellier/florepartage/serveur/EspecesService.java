package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.Espece;
import fr.umontpellier.florepartage.serveur.jpa.EspeceRepository;
import fr.umontpellier.florepartage.serveur.jpa.Observation;
import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Association d'une observation à un taxon GBIF, avec contrôle des droits.
 * Le stockage passe par JPA (PostgreSQL) : tables species et observations.
 */
@Service
public class EspecesService {
    private final ObservationRepository observations;
    private final EspeceRepository especes;
    private final ComptesService comptes;
    private final GbifClient gbif;
    private final Clock horloge;
    public record Association(EspeceDeclaree espece, boolean creee) { }

    public EspecesService(ObservationRepository observations, EspeceRepository especes,
                          ComptesService comptes, GbifClient gbif, Clock horloge) {
        this.observations = observations;
        this.especes = especes;
        this.comptes = comptes;
        this.gbif = gbif;
        this.horloge = horloge;
    }

    @Transactional
    public Association associer(String autorisation, String idSaisi, String identifiantGbif) {
        ProfilCompte auteur = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        if (identifiantGbif == null || !identifiantGbif.matches("[1-9][0-9]{0,14}"))
            throw new ErreurApi(400, "L’identifiant GBIF est invalide.");
        Observation observation = exigerAuteur(id, auteur.id());
        Espece actuelle = observation.getSpecies();
        if (actuelle != null && actuelle.getGbifId().equals(identifiantGbif))
            return new Association(MapperObservations.espece(actuelle, observation.getSpeciesAssociatedAt()), false);
        // Aucun appel réseau dans la transaction JPA n'est déclenché ici : GBIF est appelé avant l'écriture.
        EspeceDeclaree choisie = EspeceDeclaree.depuis(gbif.parIdentifiant(identifiantGbif), horloge.millis());
        Espece espece = especes.findByGbifId(choisie.identifiant())
                .orElseGet(() -> especes.save(nouvelleEspece(choisie)));
        observation.setSpecies(espece);
        observation.setSpeciesAssociatedAt(horloge.instant());
        observations.save(observation);
        return new Association(choisie, actuelle == null);
    }

    @Transactional
    public void retirer(String autorisation, String idSaisi) {
        ProfilCompte auteur = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        Observation observation = exigerAuteur(id, auteur.id());
        observation.setSpecies(null);
        observation.setSpeciesAssociatedAt(null);
        observations.save(observation);
    }

    private Espece nouvelleEspece(EspeceDeclaree choisie) {
        return new Espece(choisie.identifiant(), choisie.nomScientifique(), choisie.genre(), choisie.famille(),
                choisie.identifiantGenre(), choisie.referentiel(),
                choisie.consulteeLe() <= 0 ? null : Instant.ofEpochMilli(choisie.consulteeLe()));
    }

    private Observation exigerAuteur(UUID id, String auteurId) {
        Observation observation = observations.findById(id)
                .orElseThrow(() -> new ErreurApi(404, "Cette observation est introuvable."));
        if (!observation.getAuthor().getId().toString().equals(auteurId))
            throw new ErreurApi(403, "Seul l’auteur peut choisir ou retirer l’espèce de sa publication.");
        return observation;
    }

    private UUID identifiant(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant de publication est invalide.");
        }
    }
}
