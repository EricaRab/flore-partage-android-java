package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.AbonnementNotification;
import fr.umontpellier.florepartage.serveur.jpa.AbonnementNotificationRepository;
import fr.umontpellier.florepartage.serveur.jpa.AdhesionGroupe;
import fr.umontpellier.florepartage.serveur.jpa.AdhesionGroupeRepository;
import fr.umontpellier.florepartage.serveur.jpa.JetonFcm;
import fr.umontpellier.florepartage.serveur.jpa.JetonFcmRepository;
import fr.umontpellier.florepartage.serveur.jpa.Notification;
import fr.umontpellier.florepartage.serveur.jpa.NotificationRepository;
import fr.umontpellier.florepartage.serveur.jpa.Observation;
import fr.umontpellier.florepartage.serveur.jpa.Suivi;
import fr.umontpellier.florepartage.serveur.jpa.SuiviRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Notifications : abonnés de l'auteur et comptes abonnés à un lieu ou une
 * plante pour les publications publiques ; membres du groupe pour les
 * publications réservées à un groupe. Chaque publication crée une ligne par
 * destinataire ; l'application les relit et les marque lues, et un push FCM
 * est envoyé.
 */
@Service
public class NotificationsService {
    private static final int MAX_NOTIFICATIONS = 50;
    private final NotificationRepository notifications;
    private final SuiviRepository suivis;
    private final AbonnementNotificationRepository abonnements;
    private final AdhesionGroupeRepository adhesions;
    private final JetonFcmRepository jetonsFcm;
    private final PushService push;
    private final ComptesService comptes;
    private final UtilisateurRepository utilisateurs;
    private final Clock horloge;

    public NotificationsService(NotificationRepository notifications, SuiviRepository suivis,
                                AbonnementNotificationRepository abonnements,
                                AdhesionGroupeRepository adhesions,
                                JetonFcmRepository jetonsFcm, PushService push,
                                ComptesService comptes, UtilisateurRepository utilisateurs,
                                Clock horloge) {
        this.notifications = notifications;
        this.suivis = suivis;
        this.abonnements = abonnements;
        this.adhesions = adhesions;
        this.jetonsFcm = jetonsFcm;
        this.push = push;
        this.comptes = comptes;
        this.utilisateurs = utilisateurs;
        this.horloge = horloge;
    }

    /**
     * Crée une notification pour les destinataires concernés :
     * - publication publique : abonnés de l'auteur et comptes abonnés au lieu ou à la plante ;
     * - publication de groupe : membres du groupe, à l'exclusion de l'auteur.
     * Un brouillon reste privé et n'est jamais annoncé.
     */
    @Transactional
    public void annoncerPublication(Observation observation) {
        String visibilite = observation.getVisibility();
        boolean publique = "public".equals(visibilite);
        boolean pourGroupe = "group".equals(visibilite) && observation.getGroup() != null;
        if (!publique && !pourGroupe) return;
        Utilisateur auteur = observation.getAuthor();
        Map<UUID, Utilisateur> destinataires = new LinkedHashMap<>();
        if (pourGroupe) {
            for (AdhesionGroupe adhesion : adhesions.findByGroupId(observation.getGroup().getId())) {
                Utilisateur destinataire = adhesion.getUtilisateur();
                if (destinataire.getId().equals(auteur.getId())) continue;
                destinataires.put(destinataire.getId(), destinataire);
            }
        } else {
            for (Suivi suivi : suivis.findByFollowedId(auteur.getId())) {
                Utilisateur destinataire = suivi.getFollower();
                destinataires.put(destinataire.getId(), destinataire);
            }
            for (AbonnementNotification abonnement : abonnements.findAll()) {
                Utilisateur destinataire = abonnement.getUtilisateur();
                if (destinataire.getId().equals(auteur.getId())) continue;
                if (correspond(abonnement, observation)) {
                    destinataires.putIfAbsent(destinataire.getId(), destinataire);
                }
            }
        }
        List<String> jetons = new ArrayList<>();
        for (Utilisateur destinataire : destinataires.values()) {
            notifications.save(new Notification(destinataire, auteur, observation, "publication"));
            for (JetonFcm jeton : jetonsFcm.findByUtilisateurId(destinataire.getId())) {
                jetons.add(jeton.getToken());
            }
        }
        if (!jetons.isEmpty()) {
            String lieu = observation.getLocation() == null || observation.getLocation().isBlank()
                    ? "" : " — " + observation.getLocation();
            push.envoyer("Nouvelle publication",
                    auteur.getPseudo() + " a publié « " + observation.getPlantName() + " »" + lieu,
                    Map.of("type", "publication",
                            "observationId", observation.getId().toString(),
                            "acteurId", auteur.getId().toString()),
                    jetons);
        }
    }

    /** Un abonnement correspond si le lieu ou la plante saisi est contenu dans la publication. */
    private boolean correspond(AbonnementNotification abonnement, Observation observation) {
        String lieu = abonnement.getLocation();
        if (lieu != null && !lieu.isBlank() && observation.getLocation() != null
                && observation.getLocation().toLowerCase(Locale.ROOT)
                        .contains(lieu.trim().toLowerCase(Locale.ROOT))) {
            return true;
        }
        String plante = abonnement.getPlant();
        return plante != null && !plante.isBlank() && observation.getPlantName() != null
                && observation.getPlantName().toLowerCase(Locale.ROOT)
                        .contains(plante.trim().toLowerCase(Locale.ROOT));
    }

    /** Enregistre (ou remplace) l'abonnement lieu/plante du compte connecté. */
    @Transactional
    public void enregistrerAbonnement(String autorisation, String lieu, String plante) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = UUID.fromString(compte.id());
        Utilisateur utilisateur = utilisateurs.findById(id)
                .orElseThrow(() -> new ErreurApi(401, "Compte introuvable."));
        AbonnementNotification abonnement = abonnements.findFirstByUtilisateurId(id)
                .orElseGet(() -> new AbonnementNotification(utilisateur, "", ""));
        abonnement.setLocation(lieu == null ? "" : lieu.trim());
        abonnement.setPlant(plante == null ? "" : plante.trim());
        abonnements.save(abonnement);
    }

    @Transactional(readOnly = true)
    public Notifications lister(String autorisation) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = UUID.fromString(compte.id());
        List<NotificationPublique> liste = notifications
                .findByDestinataireIdOrderByCreatedAtDesc(id).stream()
                .limit(MAX_NOTIFICATIONS)
                .map(notification -> new NotificationPublique(
                        notification.getId().toString(), notification.getType(),
                        notification.getCreatedAt().toEpochMilli(), notification.getReadAt() != null,
                        notification.getActeur().getId().toString(), notification.getActeur().getPseudo(),
                        notification.getObservation().getId().toString(),
                        notification.getObservation().getPlantName(),
                        notification.getObservation().getLocation()))
                .toList();
        return new Notifications(liste, notifications.countByDestinataireIdAndReadAtIsNull(id));
    }

    @Transactional
    public void marquerLues(String autorisation) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = UUID.fromString(compte.id());
        Instant maintenant = horloge.instant();
        for (Notification notification : notifications.findByDestinataireIdOrderByCreatedAtDesc(id)) {
            notification.marquerLue(maintenant);
        }
    }
}
