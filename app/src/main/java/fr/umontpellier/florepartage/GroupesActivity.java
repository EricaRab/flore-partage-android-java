package fr.umontpellier.florepartage;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;

/** Liste des groupes, création et adhésion. */
public class GroupesActivity extends AppCompatActivity {
    private SessionUtilisateur session;
    private final ArrayList<GroupePublic> groupes = new ArrayList<>();
    private ArrayAdapter<String> adaptateur;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_groupes);
        BarreNavigation.installer(this, R.id.navGroupes);
        BarresSysteme.appliquer(this);
        findViewById(R.id.boutonRetourGroupes).setOnClickListener(vue -> finish());
        findViewById(R.id.boutonCreerGroupe).setOnClickListener(vue -> creer());
        adaptateur = new ArrayAdapter<>(this, R.layout.ligne_groupe, android.R.id.text1, new ArrayList<>());
        ((ListView) findViewById(R.id.listeGroupes)).setAdapter(adaptateur);
        ((ListView) findViewById(R.id.listeGroupes)).setOnItemClickListener((parent, vue, position, id) -> choisir(groupes.get(position)));
        charger();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!estEnChargement()) charger();
    }

    private boolean estEnChargement() {
        return findViewById(R.id.messageGroupes).getVisibility() == View.VISIBLE
                && getString(R.string.groupe_chargement).contentEquals(((TextView) findViewById(R.id.messageGroupes)).getText());
    }

    private void charger() {
        session = SessionUtilisateur.lire(this);
        TextView message = findViewById(R.id.messageGroupes);
        if (session == null) {
            message.setText(R.string.groupe_connexion_requise);
            message.setVisibility(View.VISIBLE);
            return;
        }
        message.setText(R.string.groupe_chargement);
        message.setVisibility(View.VISIBLE);
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) { message.setText(R.string.configurer_serveur_compte); return; }
        new Thread(() -> {
            ArrayList<GroupePublic> resultat = new ArrayList<>();
            String erreur = null;
            try {
                JSONArray liste = new ServeurApi(adresse).listerGroupes(session);
                for (int i = 0; i < liste.length(); i++) resultat.add(GroupePublic.depuisJson(liste.getJSONObject(i)));
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.groupe_erreur); }
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (messageErreur != null) { message.setText(messageErreur); return; }
                groupes.clear(); groupes.addAll(resultat);
                adaptateur.clear();
                for (GroupePublic groupe : resultat) {
                    adaptateur.add(getString(R.string.groupe_ligne, groupe.nom, groupe.nombreMembres,
                            groupe.membre ? getString(R.string.groupe_deja_rejoint) : ""));
                }
                message.setText(resultat.isEmpty() ? getString(R.string.groupe_aucun) : "");
                message.setVisibility(resultat.isEmpty() ? View.VISIBLE : View.GONE);
            });
        }).start();
    }

    private void creer() {
        if (session == null) { afficher(R.string.groupe_connexion_requise); return; }
        String nom = ((EditText) findViewById(R.id.champNomGroupe)).getText().toString().trim();
        if (nom.isEmpty()) { afficher(R.string.groupe_nom_obligatoire); return; }
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) { afficher(R.string.configurer_serveur_compte); return; }
        new Thread(() -> {
            GroupePublic cree = null;
            String erreur = null;
            try { cree = new ServeurApi(adresse).creerGroupe(nom, session); }
            catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.groupe_erreur); }
            String message = erreur;
            GroupePublic groupeCree = cree;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (message != null) { afficher(message); return; }
                ((EditText) findViewById(R.id.champNomGroupe)).setText("");
                afficher(R.string.groupe_cree);
                if (groupeCree != null) ouvrirFil(groupeCree);
            });
        }).start();
    }

    private void choisir(GroupePublic groupe) {
        if (groupe.membre) {
            ouvrirFil(groupe);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.rejoindre_groupe)
                .setMessage(getString(R.string.confirmer_rejoindre_groupe, groupe.nom))
                .setPositiveButton(R.string.rejoindre_groupe, (dialogue, bouton) -> rejoindre(groupe))
                .setNegativeButton(R.string.annuler, null)
                .show();
    }

    private void ouvrirFil(GroupePublic groupe) {
        startActivity(new Intent(this, GroupeFilActivity.class)
                .putExtra(GroupeFilActivity.EXTRA_ID, groupe.id)
                .putExtra(GroupeFilActivity.EXTRA_NOM, groupe.nom));
    }

    private void rejoindre(GroupePublic groupe) {
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) { afficher(R.string.configurer_serveur_compte); return; }
        new Thread(() -> {
            String erreur = null;
            try { new ServeurApi(adresse).rejoindreGroupe(groupe.id, session); }
            catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.groupe_erreur); }
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (message != null) afficher(message);
                else { afficher(R.string.groupe_rejoint); ouvrirFil(groupe); }
            });
        }).start();
    }

    private void afficher(int texte) { afficher(getString(texte)); }
    private void afficher(String texte) {
        TextView message = findViewById(R.id.messageGroupes);
        message.setText(texte);
        message.setVisibility(View.VISIBLE);
    }
}
