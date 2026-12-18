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

/** « J'aime » : lié à un compte (connecté) ou à un appareil (anonyme). */
@Entity
@Table(name = "likes")
public class Like {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observation_id")
    private Observation observation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Utilisateur utilisateur;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Like() { }

    public Like(Observation observation, Utilisateur utilisateur, String deviceId) {
        this.observation = observation;
        this.utilisateur = utilisateur;
        this.deviceId = deviceId;
    }

    public UUID getId() { return id; }
    public Observation getObservation() { return observation; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public String getDeviceId() { return deviceId; }
    public Instant getCreatedAt() { return createdAt; }
}
