package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import org.json.JSONException;

import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Notifications : publications des membres suivis et alertes locales. */
public class NotificationsActivity extends AppCompatActivity {
    private SwitchCompat interrupteur;
    private int numeroChargement;
    private final ActivityResultLauncher<String> demandePermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), accordee -> {
                interrupteur.setChecked(accordee);
                if (accordee) NotificationsFlore.activer(this, true);
                afficherEtat(accordee ? null : getString(R.string.notifications_permission_refusee));
            });

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_notifications);
        BarresSysteme.appliquer(this);
        NotificationsFlore.creerCanal(this);
        interrupteur = findViewById(R.id.interrupteurNotifications);
        EditText lieu = findViewById(R.id.champLieuNotifications);
        EditText plante = findViewById(R.id.champPlanteNotifications);
        interrupteur.setChecked(NotificationsFlore.actives(this));
        lieu.setText(NotificationsFlore.lieu(this));
        plante.setText(NotificationsFlore.plante(this));
        interrupteur.setOnCheckedChangeListener((bouton, actif) -> {
            if (actif && !NotificationsFlore.permissionAccordee(this)) {
                bouton.setChecked(false);
                afficherEtat(getString(R.string.notifications_permission_refusee));
                demandePermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
            NotificationsFlore.activer(this, actif);
            afficherEtat(null);
        });
        findViewById(R.id.boutonEnregistrerLieuNotifications).setOnClickListener(vue -> {
            String lieuSaisi = lieu.getText().toString();
            String planteSaisie = plante.getText().toString();
            NotificationsFlore.enregistrerLieu(this, lieuSaisi);
            NotificationsFlore.enregistrerPlante(this, planteSaisie);
            afficherEtat(getString(R.string.notifications_suivis_enregistres));
            synchroniserAbonnement(lieuSaisi, planteSaisie);
        });
        findViewById(R.id.boutonVerifierNotifications).setOnClickListener(vue -> verifier());
        findViewById(R.id.boutonActualiserNotifications).setOnClickListener(vue -> chargerNotifications());
        findViewById(R.id.boutonRetourNotifications).setOnClickListener(vue -> finish());
        afficherEtat(null);
    }

    @Override protected void onResume() {
        super.onResume();
        chargerNotifications();
        synchroniserAbonnement(NotificationsFlore.lieu(this), NotificationsFlore.plante(this));
    }

    /** Envoie l'abonnement lieu/plante au serveur pour recevoir le push, une fois connecté. */
    private void synchroniserAbonnement(String lieu, String plante) {
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (session == null) return;
        new Thread(() -> {
            try {
                new ServeurApi(session.getServeur()).enregistrerAbonnement(lieu, plante, session);
            } catch (IOException | JSONException | IllegalArgumentException ignore) {
                // L'abonnement local reste actif ; la synchronisation sera retentée à la prochaine ouverture.
            }
        }).start();
    }

    /** Relit les notifications du compte connecté (publications des membres suivis). */
    private void chargerNotifications() {
        LinearLayout liste = findViewById(R.id.listeNotificationsAbonnements);
        TextView message = findViewById(R.id.messageNotificationsAbonnements);
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (session == null) {
            liste.removeAllViews();
            message.setText(R.string.connexion_requise_reseau);
            return;
        }
        int numero = ++numeroChargement;
        message.setText(R.string.chargement_observations);
        new Thread(() -> {
            NotificationsRecues recues = null;
            ServeurApi client = null;
            String erreur = null;
            try {
                client = new ServeurApi(session.getServeur());
                recues = client.lireNotifications(session);
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.notifications_erreur);
            }
            NotificationsRecues resultat = recues;
            String messageErreur = erreur;
            ServeurApi api = client;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || numero != numeroChargement) return;
                afficherNotifications(resultat, messageErreur);
            });
            if (resultat != null && !resultat.getNotifications().isEmpty() && api != null) {
                try { api.marquerNotificationsLues(session); }
                catch (IOException | JSONException | IllegalArgumentException exception) {
                    // La lecture sera retentée à la prochaine ouverture.
                }
            }
        }).start();
    }

    private void afficherNotifications(NotificationsRecues recues, String erreur) {
        LinearLayout liste = findViewById(R.id.listeNotificationsAbonnements);
        TextView message = findViewById(R.id.messageNotificationsAbonnements);
        liste.removeAllViews();
        if (recues == null) {
            message.setText(erreur);
            return;
        }
        if (recues.getNotifications().isEmpty()) {
            message.setText(R.string.aucune_notification_abonnement);
            return;
        }
        message.setText("");
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE);
        for (NotificationPublique notification : recues.getNotifications()) {
            TextView ligne = new TextView(this);
            ligne.setTextColor(getColor(R.color.texte_principal));
            ligne.setTextSize(16);
            ligne.setPadding(0, dp(10), 0, dp(10));
            String lieu = notification.getObservationLieu() == null
                    || notification.getObservationLieu().isEmpty() ? "" : " · " + notification.getObservationLieu();
            ligne.setText(getString(R.string.notification_abonnement_ligne,
                    notification.getActeurPseudo(), notification.getObservationNom(), lieu,
                    format.format(new Date(notification.getCreeLe()))));
            if (!notification.estLue()) ligne.setTypeface(null, android.graphics.Typeface.BOLD);
            ligne.setOnClickListener(v -> startActivity(new Intent(this, DetailPublicActivity.class)
                    .putExtra(DetailPublicActivity.EXTRA_ID, notification.getObservationId())));
            liste.addView(ligne);
        }
    }

    private int dp(int valeur) { return (int) (valeur * getResources().getDisplayMetrics().density); }

    private void verifier() {
        if (!NotificationsFlore.actives(this)) {
            afficherEtat(getString(R.string.notifications_desactivees));
            return;
        }
        if (!NotificationsFlore.permissionAccordee(this)) {
            afficherEtat(getString(R.string.notifications_permission_refusee));
            demandePermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        Button bouton = findViewById(R.id.boutonVerifierNotifications);
        bouton.setEnabled(false);
        afficherEtat(getString(R.string.notifications_verification));
        NotificationsFlore.verifier(this, (nouvelles, erreur) -> {
            bouton.setEnabled(true);
            if (erreur != null) afficherEtat(erreur);
            else if (nouvelles == 0) afficherEtat(getString(R.string.notifications_aucune_nouvelle));
            else afficherEtat(getResources().getQuantityString(R.plurals.notifications_nouvelles,
                    nouvelles == 1 ? 1 : 2, nouvelles));
            afficherDerniere();
        });
    }

    private void afficherEtat(String message) {
        TextView etat = findViewById(R.id.etatNotifications);
        if (message != null) etat.setText(message);
        else etat.setText(NotificationsFlore.actives(this)
                ? R.string.notifications_etat_actives : R.string.notifications_etat_desactivees);
        afficherDerniere();
    }

    private void afficherDerniere() {
        TextView derniere = findViewById(R.id.derniereVerificationNotifications);
        long date = NotificationsFlore.derniereVerification(this);
        derniere.setText(date <= 0 ? getString(R.string.notifications_aucune_verification)
                : getString(R.string.notifications_derniere,
                NotificationsFlore.dateDerniereVerification(this)));
    }
}
