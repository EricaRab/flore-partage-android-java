package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.Espece;
import fr.umontpellier.florepartage.serveur.jpa.Groupe;
import fr.umontpellier.florepartage.serveur.jpa.Observation;

/**
 * Conversion des entités JPA vers les DTO renvoyés à l'application Android.
 * À appeler au sein d'une transaction (les associations sont en chargement paresseux).
 */
public final class MapperObservations {
    private MapperObservations() { }

    public static ObservationPublique publique(Observation observation) {
        DemandeObservation informations = new DemandeObservation(
                observation.getPlantName(),
                observation.getLocation(),
                observation.getDescription(),
                observation.getDateStart() == null ? null : observation.getDateStart().toString(),
                observation.getDateEnd() == null ? null : observation.getDateEnd().toString(),
                observation.getLatitude(),
                observation.getLongitude(),
                observation.isApproximate(),
                observation.getAccessNotes());
        String auteurId = observation.getAuthor().getId().toString();
        String auteurPseudo = observation.getAuthor().getPseudo();
        long publieeLe = observation.getPublishedAt() == null ? 0 : observation.getPublishedAt().toEpochMilli();
        EspeceDeclaree espece = observation.getSpecies() == null
                ? null : espece(observation.getSpecies(), observation.getSpeciesAssociatedAt());
        boolean audio = observation.getAudioUrl() != null && !observation.getAudioUrl().isEmpty();
        GroupeResume groupe = observation.getGroup() == null
                ? null : new GroupeResume(observation.getGroup().getId().toString(), observation.getGroup().getName());
        return new ObservationPublique(observation.getId().toString(), informations, auteurId,
                auteurPseudo, publieeLe, espece, audio, groupe, observation.getVisibility());
    }

    public static EspeceDeclaree espece(Espece espece, java.time.Instant associeeLe) {
        return new EspeceDeclaree(
                espece.getGbifId(),
                espece.getScientificName(),
                espece.getGenreId(),
                espece.getGenus(),
                espece.getFamily(),
                espece.getReferentiel(),
                associeeLe == null ? 0 : associeeLe.toEpochMilli(),
                espece.getConsultedAt() == null ? 0 : espece.getConsultedAt().toEpochMilli());
    }

    public static GroupeResume groupe(Groupe groupe) {
        return new GroupeResume(groupe.getId().toString(), groupe.getName());
    }
}
