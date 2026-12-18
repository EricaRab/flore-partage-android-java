package fr.umontpellier.florepartage.serveur.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Commentaire d'un compte sur une observation. */
@Entity
@Table(name = "comments")
public class Commentaire {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observation_id")
    private Observation observation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private Utilisateur author;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Commentaire() { }

    public Commentaire(Observation observation, Utilisateur author, String text) {
        this.observation = observation;
        this.author = author;
        this.text = text;
    }

    /** Commentaire d'un appareil sans compte : affiché sous le pseudo « Anonyme ». */
    public Commentaire(Observation observation, String deviceId, String text) {
        this.observation = observation;
        this.deviceId = deviceId;
        this.text = text;
    }

    public UUID getId() { return id; }
    public Observation getObservation() { return observation; }
    public Utilisateur getAuthor() { return author; }
    public String getDeviceId() { return deviceId; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}
