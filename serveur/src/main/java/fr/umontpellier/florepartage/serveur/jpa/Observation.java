package fr.umontpellier.florepartage.serveur.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Observation : brouillon (visibility = private) ou publication (public / group).
 * L'identifiant est fourni par le client pour l'idempotence de la publication.
 */
@Entity
@Table(name = "observations")
public class Observation {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private Utilisateur author;

    @Column(name = "plant_name", nullable = false, length = 255)
    private String plantName;

    private String location;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "date_start")
    private LocalDate dateStart;

    @Column(name = "date_end")
    private LocalDate dateEnd;

    private Double latitude;

    private Double longitude;

    @Column(nullable = false)
    private boolean approximate;

    @Column(name = "access_notes", columnDefinition = "TEXT")
    private String accessNotes;

    @Column(name = "photo_url", columnDefinition = "TEXT")
    private String photoUrl;

    @Column(name = "audio_url", columnDefinition = "TEXT")
    private String audioUrl;

    @Column(name = "empreinte_envoi", length = 64)
    private String empreinteEnvoi;

    @Column(name = "empreinte_audio", length = 64)
    private String empreinteAudio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "species_id")
    private Espece species;

    @Column(name = "species_associated_at")
    private Instant speciesAssociatedAt;

    @Column(nullable = false, length = 10)
    private String visibility = "private";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Groupe group;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Observation() { }

    public Observation(UUID id, Utilisateur author, String plantName) {
        this.id = id;
        this.author = author;
        this.plantName = plantName;
    }

    public UUID getId() { return id; }
    public Utilisateur getAuthor() { return author; }
    public String getPlantName() { return plantName; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public LocalDate getDateStart() { return dateStart; }
    public LocalDate getDateEnd() { return dateEnd; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public boolean isApproximate() { return approximate; }
    public String getAccessNotes() { return accessNotes; }
    public String getPhotoUrl() { return photoUrl; }
    public String getAudioUrl() { return audioUrl; }
    public Espece getSpecies() { return species; }
    public String getVisibility() { return visibility; }
    public Groupe getGroup() { return group; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setPlantName(String plantName) { this.plantName = plantName; }
    public void setLocation(String location) { this.location = location; }
    public void setDescription(String description) { this.description = description; }
    public void setDateStart(LocalDate dateStart) { this.dateStart = dateStart; }
    public void setDateEnd(LocalDate dateEnd) { this.dateEnd = dateEnd; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public void setApproximate(boolean approximate) { this.approximate = approximate; }
    public void setAccessNotes(String accessNotes) { this.accessNotes = accessNotes; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
    public String getEmpreinteEnvoi() { return empreinteEnvoi; }
    public String getEmpreinteAudio() { return empreinteAudio; }
    public void setEmpreinteEnvoi(String empreinteEnvoi) { this.empreinteEnvoi = empreinteEnvoi; }
    public void setEmpreinteAudio(String empreinteAudio) { this.empreinteAudio = empreinteAudio; }
    public Instant getSpeciesAssociatedAt() { return speciesAssociatedAt; }
    public void setSpecies(Espece species) { this.species = species; }
    public void setSpeciesAssociatedAt(Instant speciesAssociatedAt) { this.speciesAssociatedAt = speciesAssociatedAt; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
    public void setGroup(Groupe group) { this.group = group; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
