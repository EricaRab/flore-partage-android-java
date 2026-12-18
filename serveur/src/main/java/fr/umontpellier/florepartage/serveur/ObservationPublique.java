package fr.umontpellier.florepartage.serveur;

/** Observation exposée par l'API : auteur, lieu, visibilité et photo. */
public record ObservationPublique(String id, DemandeObservation informations,
                                 String auteurId, String auteurPseudo, long publieeLe,
                                 EspeceDeclaree espece, boolean audio, GroupeResume groupe,
                                 String visibilite) {
    public ObservationPublique(String id, DemandeObservation informations, String auteurId,
                               String auteurPseudo, long publieeLe, EspeceDeclaree espece,
                               boolean audio, GroupeResume groupe) {
        this(id, informations, auteurId, auteurPseudo, publieeLe, espece, audio, groupe, "public");
    }
    public ObservationPublique(String id, DemandeObservation informations, String auteurId,
                               String auteurPseudo, long publieeLe, EspeceDeclaree espece,
                               boolean audio) {
        this(id, informations, auteurId, auteurPseudo, publieeLe, espece, audio, null);
    }
    public ObservationPublique(String id, DemandeObservation informations, String auteurId,
                               String auteurPseudo, long publieeLe, EspeceDeclaree espece) {
        this(id, informations, auteurId, auteurPseudo, publieeLe, espece, false, null);
    }
    public ObservationPublique(String id, DemandeObservation informations, String auteurId,
                               String auteurPseudo, long publieeLe) {
        this(id, informations, auteurId, auteurPseudo, publieeLe, null, false, null);
    }

    public boolean brouillon() { return "private".equals(visibilite); }
}
