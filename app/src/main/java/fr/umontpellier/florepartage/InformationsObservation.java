package fr.umontpellier.florepartage;

/** Valeurs saisies ; les champs ajoutés après la version 0.4 peuvent manquer sur une ancienne ligne. */
public class InformationsObservation {
    private final String nomPlante;
    private final String lieu;
    private final String description;
    private final String dateDebut;
    private final String dateFin;
    private final Double latitude;
    private final Double longitude;
    private final Boolean lieuApproximatif;
    private final String indicationsAcces;

    public InformationsObservation(String nomPlante, String lieu, String description,
                                  String dateDebut, String dateFin, Double latitude,
                                  Double longitude, Boolean lieuApproximatif,
                                  String indicationsAcces) {
        this.nomPlante = nomPlante;
        this.lieu = lieu;
        this.description = description;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.latitude = latitude;
        this.longitude = longitude;
        this.lieuApproximatif = lieuApproximatif;
        this.indicationsAcces = indicationsAcces;
    }

    public String getNomPlante() { return nomPlante; }
    public String getLieu() { return lieu; }
    public String getDescription() { return description; }
    public String getDateDebut() { return dateDebut; }
    public String getDateFin() { return dateFin; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Boolean getLieuApproximatif() { return lieuApproximatif; }
    public String getIndicationsAcces() { return indicationsAcces; }
}
