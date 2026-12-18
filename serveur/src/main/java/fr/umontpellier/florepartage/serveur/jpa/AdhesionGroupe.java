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

/** Adhésion d'un utilisateur à un groupe. */
@Entity
@Table(name = "group_memberships")
public class AdhesionGroupe {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private Groupe group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private Utilisateur utilisateur;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt = Instant.now();

    protected AdhesionGroupe() { }

    public AdhesionGroupe(Groupe group, Utilisateur utilisateur) {
        this.group = group;
        this.utilisateur = utilisateur;
    }

    public UUID getId() { return id; }
    public Groupe getGroup() { return group; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public Instant getJoinedAt() { return joinedAt; }
}
