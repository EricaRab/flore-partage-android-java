package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

/** Formulaire d'inscription/connexion et profil de la session courante. */
public class CompteActivity extends AppCompatActivity {
    private static final int DEMANDE_RESEAU = 4;
    private static final int VERIFIER = 0;
    private static final int INSCRIRE = 1;
    private static final int CONNECTER = 2;
    private EditText champPseudo;
    private EditText champCourriel;
    private EditText champMotDePasse;
    private TextView messageCompte;
    private CompteViewModel modele;
    private int actionEnAttente;
    private boolean pushDemande;

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_compte);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranCompte), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        champPseudo = findViewById(R.id.champPseudo);
        champCourriel = findViewById(R.id.champCourriel);
        champMotDePasse = findViewById(R.id.champMotDePasse);
        messageCompte = findViewById(R.id.messageCompte);
        if (etat != null) actionEnAttente = etat.getInt("action_compte", VERIFIER);
        modele = new ViewModelProvider(this).get(CompteViewModel.class);
        modele.getEtat().observe(this, this::afficherEtat);
        findViewById(R.id.boutonInscrire).setOnClickListener(vue -> demanderAction(INSCRIRE));
        findViewById(R.id.boutonConnecter).setOnClickListener(vue -> demanderAction(CONNECTER));
        findViewById(R.id.boutonVerifierCompte).setOnClickListener(vue -> demanderAction(VERIFIER));
        findViewById(R.id.boutonDeconnecter).setOnClickListener(vue -> modele.deconnecter(this));
        findViewById(R.id.boutonRetourCompte).setOnClickListener(vue -> finish());
        boolean nouveauModele = modele.initialiser(this);
        if (nouveauModele && SessionUtilisateur.lire(this) != null && permissionReseau()) modele.verifier(this);
    }

    private boolean permissionReseau() {
        return Build.VERSION.SDK_INT < 37 || ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED;
    }

    private void demanderAction(int action) {
        if (!valider(action)) return;
        if (!permissionReseau()) {
            actionEnAttente = action;
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU);
            return;
        }
        lancerAction(action);
    }

    private boolean valider(int action) {
        if (action == VERIFIER) return true;
        champPseudo.setError(null);
        champCourriel.setError(null);
        champMotDePasse.setError(null);
        if (action == INSCRIRE && champPseudo.getText().toString().trim().isEmpty()) {
            champPseudo.setError(getString(R.string.erreur_pseudo));
            champPseudo.requestFocus();
            return false;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(champCourriel.getText().toString().trim()).matches()) {
            champCourriel.setError(getString(R.string.erreur_courriel));
            champCourriel.requestFocus();
            return false;
        }
        String motDePasse = champMotDePasse.getText().toString();
        if (motDePasse.codePointCount(0, motDePasse.length()) < 8) {
            champMotDePasse.setError(getString(R.string.erreur_mot_de_passe));
            champMotDePasse.requestFocus();
            return false;
        }
        return true;
    }

    private void lancerAction(int action) {
        if (!valider(action)) return;
        String courriel = champCourriel.getText().toString().trim();
        if (action == VERIFIER) modele.verifier(this);
        else if (action == INSCRIRE) modele.inscrire(this, champPseudo.getText().toString().trim(),
                courriel, champMotDePasse.getText().toString());
        else modele.connecter(this, courriel, champMotDePasse.getText().toString());
    }

    private void afficherEtat(CompteViewModel.Etat etat) {
        boolean connecte = etat.session != null;
        findViewById(R.id.formulaireCompte).setVisibility(connecte ? View.GONE : View.VISIBLE);
        findViewById(R.id.profilCompte).setVisibility(connecte ? View.VISIBLE : View.GONE);
        champPseudo.setEnabled(!etat.chargement);
        champCourriel.setEnabled(!etat.chargement);
        champMotDePasse.setEnabled(!etat.chargement);
        findViewById(R.id.boutonInscrire).setEnabled(!etat.chargement);
        findViewById(R.id.boutonConnecter).setEnabled(!etat.chargement);
        findViewById(R.id.boutonVerifierCompte).setEnabled(!etat.chargement);
        findViewById(R.id.boutonDeconnecter).setEnabled(!etat.chargement);
        messageCompte.setText(etat.message);
        if (connecte) {
            champMotDePasse.setText("");
            ((TextView) findViewById(R.id.informationsCompte)).setText(getString(R.string.profil_compte,
                    etat.session.getPseudo(), etat.session.getCourriel()));
            if (!pushDemande && !etat.chargement) {
                pushDemande = true;
                EnregistrementPush.enregistrer(this);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int demande, String[] permissions, int[] resultats) {
        super.onRequestPermissionsResult(demande, permissions, resultats);
        if (demande != DEMANDE_RESEAU) return;
        if (resultats.length > 0 && resultats[0] == PackageManager.PERMISSION_GRANTED) lancerAction(actionEnAttente);
        else messageCompte.setText(R.string.reseau_local_refuse);
    }

    @Override
    protected void onSaveInstanceState(Bundle etat) {
        etat.putInt("action_compte", actionEnAttente);
        super.onSaveInstanceState(etat);
    }
}
