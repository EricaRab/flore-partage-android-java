package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.io.IOException;

/** Choix de l'adresse et essai d'une requête GET vers le serveur Spring. */
public class ParametresServeurActivity extends AppCompatActivity {
    private static final int DEMANDE_RESEAU_LOCAL = 3;
    private EditText champAdresse;
    private Button boutonTester;
    private Button boutonEnregistrer;
    private TextView resultatConnexion;
    private boolean testEnCours;

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_parametres_serveur);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranServeur), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        champAdresse = findViewById(R.id.champAdresseServeur);
        boutonTester = findViewById(R.id.boutonTesterServeur);
        boutonEnregistrer = findViewById(R.id.boutonEnregistrerServeur);
        resultatConnexion = findViewById(R.id.resultatConnexionServeur);
        champAdresse.setText(ConfigurationServeur.lireAdresse(this));
        if (etat != null) resultatConnexion.setText(etat.getString("resultat_connexion", ""));
        boutonTester.setOnClickListener(vue -> testerConnexion());
        boutonEnregistrer.setOnClickListener(vue -> {
            String adresse = lireAdresse();
            if (adresse == null) return;
            ConfigurationServeur.enregistrer(this, adresse);
            Toast.makeText(this, R.string.adresse_serveur_enregistree, Toast.LENGTH_SHORT).show();
            finish();
        });
        findViewById(R.id.boutonRetourServeur).setOnClickListener(vue -> finish());
    }

    private String lireAdresse() {
        champAdresse.setError(null);
        try {
            return ConfigurationServeur.normaliser(champAdresse.getText().toString());
        } catch (IllegalArgumentException erreur) {
            champAdresse.setError(getString(R.string.erreur_adresse_serveur));
            champAdresse.requestFocus();
            return null;
        }
    }

    private void testerConnexion() {
        resultatConnexion.setText("");
        String adresse = lireAdresse();
        if (adresse == null || testEnCours) return;
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU_LOCAL);
            return;
        }
        testEnCours = true;
        champAdresse.setEnabled(false);
        boutonTester.setEnabled(false);
        boutonEnregistrer.setEnabled(false);
        resultatConnexion.setText(R.string.test_serveur_en_cours);
        new Thread(() -> {
            int message;
            try {
                new ServeurApi(adresse).testerConnexion();
                message = R.string.connexion_serveur_reussie;
            } catch (JSONException erreur) {
                message = R.string.erreur_reponse_serveur;
            } catch (IOException | SecurityException erreur) {
                message = R.string.erreur_connexion_serveur;
            }
            int resultat = message;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                testEnCours = false;
                champAdresse.setEnabled(true);
                boutonTester.setEnabled(true);
                boutonEnregistrer.setEnabled(true);
                resultatConnexion.setText(resultat);
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int demande, String[] permissions, int[] resultats) {
        super.onRequestPermissionsResult(demande, permissions, resultats);
        if (demande != DEMANDE_RESEAU_LOCAL) return;
        if (resultats.length > 0 && resultats[0] == PackageManager.PERMISSION_GRANTED) testerConnexion();
        else resultatConnexion.setText(R.string.reseau_local_refuse);
    }

    @Override
    protected void onSaveInstanceState(Bundle etat) {
        if (!testEnCours) etat.putString("resultat_connexion", resultatConnexion.getText().toString());
        super.onSaveInstanceState(etat);
    }
}
