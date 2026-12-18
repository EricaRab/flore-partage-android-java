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

/** Jeton FCM d'un appareil, pour les notifications push. */
@Entity
@Table(name = "fcm_tokens")
public class JetonFcm {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Utilisateur utilisateur;

    @Column(nullable = false, unique = true, columnDefinition = "TEXT")
    private String token;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected JetonFcm() { }

    public JetonFcm(Utilisateur utilisateur, String token) {
        this.utilisateur = utilisateur;
        this.token = token;
    }

    public UUID getId() { return id; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public String getToken() { return token; }
    public Instant getCreatedAt() { return createdAt; }

    /** Réattribue le jeton à un autre compte quand la même installation change d'utilisateur. */
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }
}
