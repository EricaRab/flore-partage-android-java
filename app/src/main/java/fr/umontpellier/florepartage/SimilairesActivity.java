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
import java.util.ArrayList;
import java.util.HashMap;

/** Photos rapprochées : même espèce, même genre, puis aspect visuel proche. */
public class SimilairesActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "identifiant_publication";
    private PublicationsAdapter adaptateur;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_similaires);
        BarresSysteme.appliquer(this);
        findViewById(R.id.boutonRetourSimilaires).setOnClickListener(vue -> finish());
        ((ListView) findViewById(R.id.listeSimilaires)).setOnItemClickListener((parent, vue, position, id) -> {
            if (adaptateur != null && position < adaptateur.getCount()) startActivity(new Intent(this,
                    DetailPublicActivity.class).putExtra(DetailPublicActivity.EXTRA_ID,
                    adaptateur.getItem(position).getId()));
        });
        charger();
    }

    private void charger() {
        String id = getIntent().getStringExtra(EXTRA_ID);
        TextView message = findViewById(R.id.messageSimilaires);
        if (id == null) {
            message.setText(R.string.similaires_erreur);
            message.setVisibility(View.VISIBLE);
            return;
        }
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) {
            message.setText(R.string.configurer_serveur_compte);
            message.setVisibility(View.VISIBLE);
            return;
        }
        message.setText(R.string.similaires_chargement);
        message.setVisibility(View.VISIBLE);
        new Thread(() -> {
            ArrayList<SimilairePublic> resultat = new ArrayList<>();
            String erreur = null;
            try {
                JSONArray liste = new ServeurApi(adresse).lireSimilaires(id, session);
                for (int i = 0; i < liste.length(); i++)
                    resultat.add(SimilairePublic.depuisJson(liste.getJSONObject(i)));
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.similaires_erreur);
            }
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (messageErreur != null) {
                    message.setText(messageErreur);
                    message.setVisibility(View.VISIBLE);
                    return;
                }
                HashMap<String, String> raisons = new HashMap<>();
                for (SimilairePublic similaire : resultat)
                    raisons.put(similaire.observation.getId(), libelle(similaire.raison));
                adaptateur = new PublicationsAdapter(this, adresse, session, R.layout.ligne_similaire,
                        observation -> raisons.get(observation.getId()));
                ((ListView) findViewById(R.id.listeSimilaires)).setAdapter(adaptateur);
                for (SimilairePublic similaire : resultat) adaptateur.ajouter(similaire.observation);
                message.setText(adaptateur.getCount() == 0 ? getString(R.string.similaires_aucune) : "");
                message.setVisibility(adaptateur.getCount() == 0 ? View.VISIBLE : View.GONE);
            });
        }).start();
    }

    private String libelle(String raison) {
        if ("espece".equals(raison)) return getString(R.string.similaire_espece);
        if ("image".equals(raison)) return getString(R.string.similaire_image);
        return getString(R.string.similaire_genre);
    }

    @Override protected void onDestroy() {
        if (adaptateur != null) adaptateur.close();
        super.onDestroy();
    }
}
