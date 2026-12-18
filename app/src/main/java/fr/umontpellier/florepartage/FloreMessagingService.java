package fr.umontpellier.florepartage;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/**
 * Réception des messages FCM : renouvellement du jeton et affichage quand
 * l'application est au premier plan. En arrière-plan, Android affiche lui-même
 * la notification envoyée par le serveur.
 */
public class FloreMessagingService extends FirebaseMessagingService {
    @Override public void onCreate() {
        super.onCreate();
        NotificationsFlore.creerCanal(this);
    }

    @Override public void onNewToken(@NonNull String jeton) {
        super.onNewToken(jeton);
        EnregistrementPush.enregistrerJeton(this, jeton);
    }

    @Override public void onMessageReceived(@NonNull RemoteMessage message) {
        super.onMessageReceived(message);
        RemoteMessage.Notification notification = message.getNotification();
        String titre = notification == null ? null : notification.getTitle();
        String texte = notification == null ? null : notification.getBody();
        NotificationsFlore.afficherPush(this, titre, texte, message.getData().get("observationId"));
    }
}
