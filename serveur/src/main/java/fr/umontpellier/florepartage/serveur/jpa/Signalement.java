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

/** Signalement d'une publication (contenu problématique). */
@Entity
@Table(name = "reports")
public class Signalement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observation_id")
    private Observation observation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id")
    private Utilisateur reporter;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(length = 100)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Signalement() { }

    public Signalement(Observation observation, Utilisateur reporter, String deviceId, String reason) {
        this.observation = observation;
        this.reporter = reporter;
        this.deviceId = deviceId;
        this.reason = reason;
    }

    public UUID getId() { return id; }
    public Observation getObservation() { return observation; }
    public Utilisateur getReporter() { return reporter; }
    public String getDeviceId() { return deviceId; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
