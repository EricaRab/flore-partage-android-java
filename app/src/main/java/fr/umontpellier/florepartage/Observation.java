package fr.umontpellier.florepartage;

/** Les informations d'une observation enregistrée sur le téléphone. */
public class Observation {
    private final long id;
    private final String nomPhoto;
    private final long enregistreeLe;
    private final InformationsObservation informations;

    public Observation(long id, String nomPhoto, long enregistreeLe,
                       InformationsObservation informations) {
        this.id = id;
        this.nomPhoto = nomPhoto;
        this.enregistreeLe = enregistreeLe;
        this.informations = informations;
    }

    public long getId() { return id; }
    public String getNomPhoto() { return nomPhoto; }
    public long getEnregistreeLe() { return enregistreeLe; }
    public InformationsObservation getInformations() { return informations; }
}
