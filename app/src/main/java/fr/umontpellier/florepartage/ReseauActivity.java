package fr.umontpellier.florepartage;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Annuaire des membres : rechercher un pseudo, suivre ou ne plus suivre.
 * Le bouton « Suivre » n'apparaît que pour un compte connecté.
 */
public class ReseauActivity extends AppCompatActivity {
    private ListView liste;
    private TextView message;
    private EditText recherche;
    private UtilisateursAdapter adaptateur;
    private SessionUtilisateur session;
    private int numeroChargement;
    private final Set<String> enCours = new HashSet<>();

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_reseau);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranReseau), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        liste = findViewById(R.id.listeMembres);
        message = findViewById(R.id.messageReseau);
        recherche = findViewById(R.id.champRechercheMembre);
        findViewById(R.id.boutonRetourReseau).setOnClickListener(vue -> finish());
        session = SessionUtilisateur.lire(this);
        if (session == null) {
            message.setText(R.string.connexion_requise_reseau);
            findViewById(R.id.boutonRechercherMembre).setEnabled(false);
            return;
        }
        adaptateur = new UtilisateursAdapter(this, this::basculerSuivi);
        liste.setAdapter(adaptateur);
        findViewById(R.id.boutonRechercherMembre).setOnClickListener(
                vue -> charger(recherche.getText().toString()));
        charger("");
    }

    private void charger(String texte) {
        int numero = ++numeroChargement;
        message.setText(R.string.chargement_observations);
        String rechercheTexte = texte;
        new Thread(() -> {
            List<ProfilPublic> profils = null;
            String erreur = null;
            try {
                profils = new ServeurApi(session.getServeur()).chercherComptes(rechercheTexte, session);
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.erreur_connexion_serveur);
            }
            List<ProfilPublic> resultat = profils;
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || numero != numeroChargement) return;
                if (resultat == null) { message.setText(messageErreur); return; }
                adaptateur.clear();
                adaptateur.addAll(resultat);
                message.setText(resultat.isEmpty() ? getString(R.string.aucun_membre) : "");
            });
        }).start();
    }

    private void basculerSuivi(ProfilPublic profil) {
        if (session == null || enCours.contains(profil.getId())) return;
        enCours.add(profil.getId());
        message.setText(R.string.interaction_en_cours);
        new Thread(() -> {
            ProfilPublic maj = null;
            String erreur = null;
            try {
                ServeurApi api = new ServeurApi(session.getServeur());
                maj = profil.estSuivi() ? api.nePlusSuivre(profil.getId(), session)
                        : api.suivre(profil.getId(), session);
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.erreur_suivi);
            }
            ProfilPublic resultat = maj;
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                enCours.remove(profil.getId());
                if (resultat == null) { message.setText(messageErreur); return; }
                remplacer(resultat);
                message.setText("");
            });
        }).start();
    }

    /** Remplace la ligne concernée pour mettre à jour le bouton sans recharger la liste. */
    private void remplacer(ProfilPublic profil) {
        for (int i = 0; i < adaptateur.getCount(); i++) {
            ProfilPublic actuel = adaptateur.getItem(i);
            if (actuel != null && actuel.getId().equals(profil.getId())) {
                adaptateur.remove(actuel);
                adaptateur.insert(profil, i);
                return;
            }
        }
    }
}
