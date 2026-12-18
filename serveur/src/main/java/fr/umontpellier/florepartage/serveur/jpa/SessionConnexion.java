package fr.umontpellier.florepartage.serveur.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Session de connexion d'un compte (jeton haché). */
@Entity
@Table(name = "sessions")
public class SessionConnexion {
    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private Utilisateur utilisateur;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected SessionConnexion() { }

    public SessionConnexion(String tokenHash, Utilisateur utilisateur, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.utilisateur = utilisateur;
        this.expiresAt = expiresAt;
    }

    public String getTokenHash() { return tokenHash; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public Instant getExpiresAt() { return expiresAt; }
}
