package fr.umontpellier.florepartage;

import android.content.Intent;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * « Mes observations » : celles du compte connecté sur le serveur (brouillons
 * compris), ou celles enregistrées sur l'appareil en mode anonyme.
 */
public class ListeObservationsActivity extends AppCompatActivity {
    private ListView liste;
    private TextView messageListe;
    private ObservationsAdapter adaptateurLocal;
    private PublicationsAdapter adaptateurServeur;
    private int numeroChargement;

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_liste_observations);
        BarreNavigation.installer(this, R.id.navCarnet);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranListe),
                (vue, insets) -> {
                    Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
                    return insets;
                });
        messageListe = findViewById(R.id.messageListe);
        liste = findViewById(R.id.listeObservations);
        liste.setEmptyView(messageListe);
        adaptateurLocal = new ObservationsAdapter(this);
        findViewById(R.id.boutonRetourListe).setOnClickListener(vue -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        chargerObservations();
    }

    @Override
    protected void onDestroy() {
        if (adaptateurServeur != null) adaptateurServeur.close();
        super.onDestroy();
    }

    private void chargerObservations() {
        int chargement = ++numeroChargement;
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (session != null && session.getServeur().equals(ConfigurationServeur.lireAdresse(this))) {
            chargerDepuisServeur(chargement, session);
        } else {
            chargerLocalement(chargement, session);
        }
    }

    private void chargerDepuisServeur(int chargement, SessionUtilisateur session) {
        messageListe.setText(R.string.chargement_observations);
        new Thread(() -> {
            List<ObservationPublique> observations = null;
            String erreur = null;
            try {
                observations = new ServeurApi(session.getServeur()).lireMesObservations(session);
            } catch (ErreurApi exception) {
                erreur = exception.getMessage();
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.erreur_lecture_observations);
            }
            List<ObservationPublique> resultat = observations;
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || chargement != numeroChargement) return;
                if (resultat == null) {
                    afficherServeur(new ArrayList<>(), session);
                    messageListe.setText(message);
                    return;
                }
                afficherServeur(resultat, session);
                messageListe.setText(R.string.aucune_observation);
            });
        }).start();
    }

    private void afficherServeur(List<ObservationPublique> observations, SessionUtilisateur session) {
        if (adaptateurServeur == null) {
            adaptateurServeur = new PublicationsAdapter(this, session.getServeur(), session,
                    R.layout.ligne_publication,
                    observation -> observation.estBrouillon() ? getString(R.string.brouillon) : null);
            liste.setOnItemClickListener((parent, vue, position, id) -> {
                ObservationPublique observation = adaptateurServeur.getItem(position);
                if (observation == null) return;
                Intent intention = new Intent(this, DetailPublicActivity.class);
                intention.putExtra(DetailPublicActivity.EXTRA_ID, observation.getId());
                startActivity(intention);
            });
        }
        adaptateurServeur.clear();
        for (ObservationPublique observation : observations) adaptateurServeur.ajouter(observation);
        liste.setAdapter(adaptateurServeur);
        adaptateurServeur.notifyDataSetChanged();
    }

    private void chargerLocalement(int chargement, SessionUtilisateur session) {
        if (adaptateurServeur != null) { adaptateurServeur.close(); adaptateurServeur = null; }
        messageListe.setText(R.string.chargement_observations);
        liste.setAdapter(adaptateurLocal);
        liste.setOnItemClickListener((parent, vue, position, id) -> {
            Observation observation = adaptateurLocal.getItem(position);
            if (observation == null) return;
            Intent intention = new Intent(this, DetailObservationActivity.class);
            intention.putExtra(DetailObservationActivity.EXTRA_ID, observation.getId());
            startActivity(intention);
        });
        new Thread(() -> {
            ArrayList<Observation> observations;
            try (BaseObservations base = new BaseObservations(getApplicationContext())) {
                observations = base.lister(session == null ? null : session.getId());
            } catch (SQLiteException erreur) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || chargement != numeroChargement) return;
                    messageListe.setText(R.string.erreur_lecture_observations);
                    Toast.makeText(this, R.string.erreur_lecture_observations,
                            Toast.LENGTH_LONG).show();
                });
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || chargement != numeroChargement) return;
                adaptateurLocal.clear();
                adaptateurLocal.addAll(observations);
                messageListe.setText(R.string.aucune_observation);
            });
        }).start();
    }
}
