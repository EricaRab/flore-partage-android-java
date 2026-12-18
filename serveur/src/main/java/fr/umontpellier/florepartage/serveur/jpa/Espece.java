package fr.umontpellier.florepartage.serveur.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Espèce botanique annotée (référence GBIF). */
@Entity
@Table(name = "species")
public class Espece {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "gbif_id", length = 20, unique = true)
    private String gbifId;

    @Column(name = "scientific_name")
    private String scientificName;

    private String genus;

    private String family;

    @Column(name = "genre_id", length = 20)
    private String genreId;

    @Column(length = 100)
    private String referentiel;

    @Column(name = "consulted_at")
    private Instant consultedAt;

    protected Espece() { }

    public Espece(String gbifId, String scientificName, String genus, String family,
                  String genreId, String referentiel, Instant consultedAt) {
        this.gbifId = gbifId;
        this.scientificName = scientificName;
        this.genus = genus;
        this.family = family;
        this.genreId = genreId;
        this.referentiel = referentiel;
        this.consultedAt = consultedAt;
    }

    public UUID getId() { return id; }
    public String getGbifId() { return gbifId; }
    public String getScientificName() { return scientificName; }
    public String getGenus() { return genus; }
    public String getFamily() { return family; }
    public String getGenreId() { return genreId; }
    public String getReferentiel() { return referentiel; }
    public Instant getConsultedAt() { return consultedAt; }
}
