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

/** Groupe d'utilisateurs. */
@Entity
@Table(name = "groups")
public class Groupe {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private Utilisateur owner;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Groupe() { }

    public Groupe(String name, Utilisateur owner) {
        this.name = name;
        this.owner = owner;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public Utilisateur getOwner() { return owner; }
    public Instant getCreatedAt() { return createdAt; }
}
