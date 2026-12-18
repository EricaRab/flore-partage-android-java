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

/** Relation « un utilisateur suit un autre utilisateur ». */
@Entity
@Table(name = "follows")
public class Suivi {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "follower_id")
    private Utilisateur follower;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "followed_id")
    private Utilisateur followed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Suivi() { }

    public Suivi(Utilisateur follower, Utilisateur followed) {
        this.follower = follower;
        this.followed = followed;
    }

    public UUID getId() { return id; }
    public Utilisateur getFollower() { return follower; }
    public Utilisateur getFollowed() { return followed; }
    public Instant getCreatedAt() { return createdAt; }
}
