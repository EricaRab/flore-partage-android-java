package fr.umontpellier.florepartage;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;

/** Fil d'un groupe, accessible uniquement à ses membres. */
public class GroupeFilActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "identifiant_groupe";
    public static final String EXTRA_NOM = "nom_groupe";
    private PublicationsAdapter adaptateur;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_groupe_fil);
        BarresSysteme.appliquer(this);
        findViewById(R.id.boutonRetourGroupeFil).setOnClickListener(vue -> finish());
        String nom = getIntent().getStringExtra(EXTRA_NOM);
        ((TextView) findViewById(R.id.titreGroupeFil)).setText(nom == null ? getString(R.string.groupe_publications) : nom);
        ((ListView) findViewById(R.id.listeGroupeFil)).setOnItemClickListener((parent, vue, position, id) -> {
            if (adaptateur == null || position >= adaptateur.getCount()) return;
            startActivity(new Intent(this, DetailPublicActivity.class)
                    .putExtra(DetailPublicActivity.EXTRA_ID, adaptateur.getItem(position).getId()));
        });
        charger();
    }

    private void charger() {
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        TextView message = findViewById(R.id.messageGroupeFil);
        if (session == null) { message.setText(R.string.groupe_connexion_requise); return; }
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) { message.setText(R.string.configurer_serveur_compte); return; }
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) { message.setText(R.string.groupe_erreur); return; }
        message.setText(R.string.chargement_observations);
        new Thread(() -> {
            JSONArray liste = null;
            String erreur = null;
            try { liste = new ServeurApi(adresse).listerPublicationsGroupe(id, session); }
            catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.groupe_erreur); }
            JSONArray resultat = liste;
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (messageErreur != null) { message.setText(messageErreur); return; }
                if (adaptateur == null) {
                    adaptateur = new PublicationsAdapter(this, adresse, session);
                    ((ListView) findViewById(R.id.listeGroupeFil)).setAdapter(adaptateur);
                }
                for (int i = 0; i < resultat.length(); i++) {
                    try { adaptateur.ajouter(ObservationPublique.depuisJson(resultat.getJSONObject(i))); }
                    catch (JSONException exception) { /* Une entrée illisible est ignorée. */ }
                }
                message.setText(adaptateur.getCount() == 0 ? getString(R.string.groupe_publications_vides) : "");
                message.setVisibility(adaptateur.getCount() == 0 ? View.VISIBLE : View.GONE);
            });
        }).start();
    }

    @Override protected void onDestroy() {
        if (adaptateur != null) adaptateur.close();
        super.onDestroy();
    }
}
