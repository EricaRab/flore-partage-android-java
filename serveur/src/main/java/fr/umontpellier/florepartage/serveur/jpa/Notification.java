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

/**
 * Notification d'un abonné : « l'utilisateur {@code acteur} a publié
 * l'observation {@code observation} ». La date de lecture reste nulle
 * tant que l'abonné n'a pas ouvert ses notifications.
 */
@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private Utilisateur destinataire;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id")
    private Utilisateur acteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observation_id")
    private Observation observation;

    @Column(nullable = false, length = 20)
    private String type;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Notification() { }

    public Notification(Utilisateur destinataire, Utilisateur acteur, Observation observation, String type) {
        this.destinataire = destinataire;
        this.acteur = acteur;
        this.observation = observation;
        this.type = type;
    }

    public UUID getId() { return id; }
    public Utilisateur getDestinataire() { return destinataire; }
    public Utilisateur getActeur() { return acteur; }
    public Observation getObservation() { return observation; }
    public String getType() { return type; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void marquerLue(Instant instant) {
        if (readAt == null) readAt = instant;
    }
}
