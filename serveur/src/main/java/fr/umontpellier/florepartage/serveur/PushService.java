package fr.umontpellier.florepartage.serveur;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Envoi des notifications push FCM. Le service reste facultatif : sans fichier
 * de compte de service Firebase, il ne fait rien et le reste de l'application
 * continue de fonctionner (les notifications sont alors lues dans l'application).
 */
@Service
public class PushService {
    private static final Logger journal = LoggerFactory.getLogger(PushService.class);
    private static final String NOM_APPLICATION = "florepartage";
    private final FirebaseMessaging messagerie;

    public PushService(@Value("${flore.firebase.credentials:}") String cheminCompte) {
        this.messagerie = initialiser(cheminCompte);
    }

    /** Vrai quand un compte de service Firebase valide a été chargé. */
    public boolean estActif() {
        return messagerie != null;
    }

    private FirebaseMessaging initialiser(String cheminCompte) {
        if (cheminCompte == null || cheminCompte.isBlank()) {
            journal.info("Push FCM désactivé : flore.firebase.credentials n'est pas renseigné.");
            return null;
        }
        File fichier = new File(cheminCompte);
        if (!fichier.isFile()) {
            journal.warn("Push FCM désactivé : fichier de compte introuvable ({}).", fichier.getAbsolutePath());
            return null;
        }
        try (InputStream flux = new FileInputStream(fichier)) {
            GoogleCredentials identifiants = GoogleCredentials.fromStream(flux);
            FirebaseOptions.Builder constructeur = FirebaseOptions.builder().setCredentials(identifiants);
            if (identifiants instanceof ServiceAccountCredentials compte) {
                constructeur.setProjectId(compte.getProjectId());
            }
            FirebaseOptions options = constructeur.build();
            FirebaseApp application = FirebaseApp.getApps().stream()
                    .filter(app -> NOM_APPLICATION.equals(app.getName()))
                    .findFirst()
                    .orElseGet(() -> FirebaseApp.initializeApp(options, NOM_APPLICATION));
            journal.info("Push FCM activé (projet {}).", options.getProjectId());
            return FirebaseMessaging.getInstance(application);
        } catch (Exception erreur) {
            journal.error("Push FCM désactivé : compte de service illisible.", erreur);
            return null;
        }
    }

    /**
     * Envoie une notification à chaque jeton. Un jeton invalide est simplement
     * ignoré : il sera retiré par l'application lors d'une prochaine ouverture.
     * Un message « notification » est affiché par Android même si l'application
     * est fermée ; les données permettent d'ouvrir la bonne publication.
     */
    public void envoyer(String titre, String texte, Map<String, String> donnees, List<String> jetons) {
        if (messagerie == null || jetons == null || jetons.isEmpty()) return;
        for (String jeton : jetons) {
            Message message = Message.builder()
                    .setToken(jeton)
                    .setNotification(Notification.builder().setTitle(titre).setBody(texte).build())
                    .putAllData(donnees == null ? Map.of() : donnees)
                    .setAndroidConfig(AndroidConfig.builder()
                            .setPriority(AndroidConfig.Priority.HIGH)
                            .setNotification(AndroidNotification.builder()
                                    .setChannelId("nouvelles_publications")
                                    .build())
                            .build())
                    .build();
            try {
                messagerie.send(message);
            } catch (FirebaseMessagingException erreur) {
                journal.debug("Envoi FCM ignoré pour un jeton : {}", erreur.getMessage());
            }
        }
    }
}
