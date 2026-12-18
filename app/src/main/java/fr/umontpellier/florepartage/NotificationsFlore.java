package fr.umontpellier.florepartage;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Notifications Android : alertes locales par lieu/plante et messages FCM. */
public final class NotificationsFlore {
    private static final String PREFERENCES = "notifications";
    private static final String CLE_ACTIVES = "actives";
    private static final String CLE_LIEU = "lieu";
    private static final String CLE_PLANTE = "plante";
    private static final String CLE_DERNIERE = "derniere";
    private static final String CANAL = "nouvelles_publications";
    private static final AtomicBoolean EN_COURS = new AtomicBoolean();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());

    public interface Resultat { void termine(int nouvelles, String erreur); }

    private NotificationsFlore() { }

    public static void creerCanal(Context contexte) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel canal = new NotificationChannel(CANAL,
                contexte.getString(R.string.canal_notifications),
                NotificationManager.IMPORTANCE_DEFAULT);
        canal.setDescription(contexte.getString(R.string.canal_notifications_description));
        NotificationManager gestionnaire = contexte.getSystemService(NotificationManager.class);
        if (gestionnaire != null) gestionnaire.createNotificationChannel(canal);
    }

    public static boolean actives(Context contexte) {
        return preferences(contexte).getBoolean(CLE_ACTIVES, false);
    }

    public static void activer(Context contexte, boolean actif) {
        SharedPreferences preferences = preferences(contexte);
        SharedPreferences.Editor edition = preferences.edit().putBoolean(CLE_ACTIVES, actif);
        if (actif && !preferences.getBoolean(CLE_ACTIVES, false)) {
            // Ne pas notifier toutes les publications déjà présentes à l'activation.
            edition.putLong(CLE_DERNIERE, System.currentTimeMillis());
        }
        edition.apply();
        if (!actif) NotificationManagerCompat.from(contexte).cancelAll();
    }

    public static String lieu(Context contexte) {
        return preferences(contexte).getString(CLE_LIEU, "");
    }

    public static void enregistrerLieu(Context contexte, String lieu) {
        preferences(contexte).edit().putString(CLE_LIEU, lieu == null ? "" : lieu.trim()).apply();
    }

    public static String plante(Context contexte) {
        return preferences(contexte).getString(CLE_PLANTE, "");
    }

    public static void enregistrerPlante(Context contexte, String plante) {
        preferences(contexte).edit().putString(CLE_PLANTE, plante == null ? "" : plante.trim()).apply();
    }

    public static long derniereVerification(Context contexte) {
        return preferences(contexte).getLong(CLE_DERNIERE, 0);
    }

    public static String dateDerniereVerification(Context contexte) {
        long date = derniereVerification(contexte);
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE)
                .format(new Date(date));
    }

    public static boolean permissionAccordee(Context contexte) {
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(contexte,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void verifier(Context contexte, Resultat rappel) {
        Context application = contexte.getApplicationContext();
        if (!actives(application)) {
            if (rappel != null) rappel.termine(0, application.getString(R.string.notifications_desactivees));
            return;
        }
        if (!permissionAccordee(application)) {
            if (rappel != null) rappel.termine(0, application.getString(R.string.notifications_permission_refusee));
            return;
        }
        if (SessionUtilisateur.lire(application) != null) {
            // Connecté : le serveur envoie le push pour les abonnements lieu/plante.
            if (rappel != null) rappel.termine(0, application.getString(R.string.alertes_par_push));
            return;
        }
        if (!EN_COURS.compareAndSet(false, true)) {
            if (rappel != null) rappel.termine(0, application.getString(R.string.notifications_verification_en_cours));
            return;
        }
        creerCanal(application);
        long depuisCalcule = derniereVerification(application);
        if (depuisCalcule <= 0) {
            depuisCalcule = System.currentTimeMillis();
            preferences(application).edit().putLong(CLE_DERNIERE, depuisCalcule).apply();
        }
        final long depuis = depuisCalcule;
        String lieu = lieu(application);
        String plante = plante(application);
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(application)); }
        catch (IllegalArgumentException erreur) {
            EN_COURS.set(false);
            if (rappel != null) rappel.termine(0, application.getString(R.string.configurer_serveur_compte));
            return;
        }
        new Thread(() -> {
            int nouvelles = 0;
            String erreur = null;
            try {
                SessionUtilisateur session = SessionUtilisateur.lire(application);
                JSONObject reponse = new ServeurApi(adresse).lireNouveautes(depuis, lieu, plante, session);
                JSONArray liste = reponse.getJSONArray("observations");
                long maintenant = reponse.getLong("maintenant");
                for (int i = 0; i < liste.length(); i++) {
                    ObservationPublique observation = ObservationPublique.depuisJson(liste.getJSONObject(i));
                    // L'auteur connecté n'a pas besoin d'être notifié de sa propre publication.
                    if (session != null && session.getId().equals(observation.getAuteurId())) continue;
                    poster(application, observation);
                    nouvelles++;
                }
                preferences(application).edit().putLong(CLE_DERNIERE, maintenant).apply();
            } catch (ErreurApi exception) {
                erreur = exception.getStatut() == 404
                        ? application.getString(R.string.serveur_notifications_indisponible) : exception.getMessage();
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = application.getString(R.string.notifications_erreur);
            }
            EN_COURS.set(false);
            if (rappel != null) {
                int nombre = nouvelles;
                String message = erreur;
                PRINCIPAL.post(() -> rappel.termine(nombre, message));
            }
        }).start();
    }

    private static void poster(Context contexte, ObservationPublique observation) {
        if (!permissionAccordee(contexte)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(contexte,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        String texte = observation.getGroupe() == null
                ? contexte.getString(R.string.notification_texte,
                observation.getInformations().getNomPlante(), observation.getInformations().getLieu())
                : contexte.getString(R.string.notification_texte_groupe,
                observation.getInformations().getNomPlante(), observation.getInformations().getLieu(),
                observation.getGroupe().nom);
        Intent intention = new Intent(contexte, DetailPublicActivity.class)
                .putExtra(DetailPublicActivity.EXTRA_ID, observation.getId())
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent action = PendingIntent.getActivity(contexte, observation.getId().hashCode(), intention,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(contexte, CANAL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(contexte.getString(R.string.notification_nouvelle_publication))
                .setContentText(texte)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(texte))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(action)
                .setAutoCancel(true);
        NotificationManagerCompat.from(contexte).notify(observation.getId().hashCode(), notification.build());
    }

    /**
     * Affiche une notification reçue par FCM quand l'application est au premier
     * plan. Quand elle est en arrière-plan ou fermée, Android affiche lui-même
     * le message « notification » envoyé par le serveur.
     */
    public static void afficherPush(Context contexte, String titre, String texte, String observationId) {
        if (!permissionAccordee(contexte)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(contexte,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        creerCanal(contexte);
        String titreAffiche = titre == null || titre.trim().isEmpty()
                ? contexte.getString(R.string.notification_nouvelle_publication) : titre;
        String corps = texte == null ? "" : texte;
        String identifiant = observationId;
        if (identifiant != null && !identifiant.isEmpty()) {
            try { UUID.fromString(identifiant); }
            catch (IllegalArgumentException erreur) { identifiant = null; }
        }
        Intent intention;
        int code;
        if (identifiant != null && !identifiant.isEmpty()) {
            intention = new Intent(contexte, DetailPublicActivity.class)
                    .putExtra(DetailPublicActivity.EXTRA_ID, identifiant);
            code = identifiant.hashCode();
        } else {
            intention = new Intent(contexte, NotificationsActivity.class);
            code = (int) (System.currentTimeMillis() & 0x7fffffff);
        }
        intention.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent action = PendingIntent.getActivity(contexte, code, intention,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(contexte, CANAL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(titreAffiche)
                .setContentText(corps)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(corps))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(action)
                .setAutoCancel(true);
        NotificationManagerCompat.from(contexte).notify(code, notification.build());
    }

    private static SharedPreferences preferences(Context contexte) {
        return contexte.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}