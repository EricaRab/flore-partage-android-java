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

import java.util.UUID;

/** Abonnement de notification : un lieu et/ou une plante suivis. */
@Entity
@Table(name = "notification_subscriptions")
public class AbonnementNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private Utilisateur utilisateur;

    @Column(columnDefinition = "TEXT")
    private String location;

    @Column(columnDefinition = "TEXT")
    private String plant;

    protected AbonnementNotification() { }

    public AbonnementNotification(Utilisateur utilisateur, String location, String plant) {
        this.utilisateur = utilisateur;
        this.location = location;
        this.plant = plant;
    }

    public UUID getId() { return id; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public String getLocation() { return location; }
    public String getPlant() { return plant; }

    public void setLocation(String location) { this.location = location; }
    public void setPlant(String plant) { this.plant = plant; }
}
