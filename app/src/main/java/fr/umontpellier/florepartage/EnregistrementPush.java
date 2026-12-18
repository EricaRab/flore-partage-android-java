package fr.umontpellier.florepartage;

import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONException;

import java.io.IOException;

/**
 * Enregistre le jeton FCM de l'appareil auprès du serveur, uniquement quand un
 * compte est connecté. Sans fichier google-services.json, Firebase n'est pas
 * initialisé : la méthode ne fait rien et l'application reste utilisable.
 */
public final class EnregistrementPush {
    private static final String JOURNAL = "FlorePush";

    private EnregistrementPush() { }

    /** À appeler à l'ouverture de l'application et après une connexion. */
    public static void enregistrer(Context contexte) {
        if (SessionUtilisateur.lire(contexte) == null) return;
        NotificationsFlore.creerCanal(contexte);
        try {
            if (FirebaseApp.getApps(contexte).isEmpty()) return;
            FirebaseMessaging.getInstance().getToken()
                    .addOnSuccessListener(jeton -> enregistrerJeton(contexte, jeton))
                    .addOnFailureListener(erreur -> Log.d(JOURNAL, "Jeton FCM indisponible", erreur));
        } catch (RuntimeException erreur) {
            // Firebase n'est pas configuré sur cette installation : le push reste inactif.
            Log.d(JOURNAL, "Firebase non configuré", erreur);
        }
    }

    /** Envoie un jeton au serveur depuis un fil de fond. */
    static void enregistrerJeton(Context contexte, String jeton) {
        SessionUtilisateur session = SessionUtilisateur.lire(contexte);
        if (session == null || jeton == null || jeton.trim().isEmpty()) return;
        Context application = contexte.getApplicationContext();
        new Thread(() -> {
            try {
                new ServeurApi(session.getServeur()).enregistrerJetonFcm(jeton, session);
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                Log.d(JOURNAL, "Enregistrement du jeton impossible", exception);
            }
        }).start();
    }
}
