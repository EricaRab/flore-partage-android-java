package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** Consultation contextuelle depuis une observation ; le nom original n'est pas modifié. */
public class BotaniqueActivity extends AppCompatActivity {
    public static final String EXTRA_NOM = "nom_plante_recherche";
    public static final String EXTRA_LOCAL = "observation_locale", EXTRA_PUBLIC = "observation_publique", EXTRA_RETIRER = "peut_retirer_espece";
    private static final int DEMANDE_RESEAU = 8;
    private static final int RECHERCHER = 0, ASSOCIER = 1, RETIRER = 2;
    private BotaniqueViewModel modele;
    private EditText nom;
    private String nomEnAttente;
    private int actionEnAttente;
    private AlertDialog confirmation;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_botanique);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranBotanique), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom); return insets;
        });
        nom = findViewById(R.id.champNomBotanique);
        String initial = getIntent().getStringExtra(EXTRA_NOM);
        nom.setText(initial);
        if (etat != null) { nomEnAttente = etat.getString("nom_attente"); actionEnAttente = etat.getInt("action_attente"); }
        modele = new ViewModelProvider(this).get(BotaniqueViewModel.class);
        modele.getEtat().observe(this, this::afficher);
        findViewById(R.id.boutonRechercherBotanique).setOnClickListener(v -> rechercher());
        findViewById(R.id.boutonRetourBotanique).setOnClickListener(v -> finish());
        findViewById(R.id.boutonAssocierEspece).setOnClickListener(v -> confirmer(false));
        findViewById(R.id.boutonRetirerEspece).setOnClickListener(v -> confirmer(true));
        modele.initialiser(this, initial);
    }

    private void rechercher() {
        String saisie = nom.getText().toString().trim();
        if (saisie.length() < 2 || saisie.length() > 100) { nom.setError(getString(R.string.erreur_nom_botanique)); return; }
        nom.setError(null);
        nomEnAttente = saisie;
        demander(RECHERCHER);
    }

    private boolean cible() { return getIntent().getLongExtra(EXTRA_LOCAL, -1) > 0 || getIntent().getStringExtra(EXTRA_PUBLIC) != null; }
    private void confirmer(boolean retirer) {
        FicheBotanique fiche = modele.getEtat().getValue().fiche;
        if (!retirer && (fiche == null || !fiche.peutAssocier())) return;
        confirmation = new AlertDialog.Builder(this).setTitle(retirer ? R.string.retirer_espece : R.string.associer_espece)
                .setMessage(retirer ? getString(R.string.confirmer_retrait_espece) : getString(R.string.confirmer_espece, fiche.nomAccepte,
                        getString(getIntent().getStringExtra(EXTRA_PUBLIC) == null ? R.string.portee_espece_locale : R.string.portee_espece_publique)))
                .setNegativeButton(R.string.annuler, null)
                .setPositiveButton(retirer ? R.string.retirer_espece : R.string.associer_espece, (dialogue, bouton) -> demander(retirer ? RETIRER : ASSOCIER)).show();
    }
    private void demander(int action) {
        boolean reseau = action == RECHERCHER || getIntent().getStringExtra(EXTRA_PUBLIC) != null;
        if (reseau && Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            actionEnAttente = action;
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU);
            return;
        }
        executer(action);
    }
    private void executer(int action) {
        if (action == RECHERCHER) modele.rechercher(this, nomEnAttente);
        else modele.choisir(this, getIntent().getLongExtra(EXTRA_LOCAL, -1), getIntent().getStringExtra(EXTRA_PUBLIC), action == RETIRER);
    }

    private void afficher(BotaniqueViewModel.Etat etat) {
        if (etat.choixTermine) { setResult(RESULT_OK); finish(); return; }
        nom.setEnabled(!etat.enCours);
        findViewById(R.id.boutonRechercherBotanique).setEnabled(!etat.enCours);
        ((TextView) findViewById(R.id.messageBotanique)).setText(etat.message);
        FicheBotanique fiche = etat.fiche;
        findViewById(R.id.boutonAssocierEspece).setVisibility(cible() ? View.VISIBLE : View.GONE);
        findViewById(R.id.boutonAssocierEspece).setEnabled(!etat.enCours && fiche != null && fiche.peutAssocier());
        findViewById(R.id.boutonRetirerEspece).setVisibility(cible() && getIntent().getBooleanExtra(EXTRA_RETIRER, false) ? View.VISIBLE : View.GONE);
        findViewById(R.id.boutonRetirerEspece).setEnabled(!etat.enCours);
        TextView aide = findViewById(R.id.aideAssociationEspece);
        aide.setVisibility(cible() ? View.VISIBLE : View.GONE);
        aide.setText(fiche != null && fiche.trouvee() && fiche.rangAccepte == null
                ? R.string.actualiser_pour_associer : R.string.aide_association_espece);
        View resultat = findViewById(R.id.resultatBotanique);
        resultat.setVisibility(fiche == null ? View.GONE : View.VISIBLE);
        findViewById(R.id.boutonSourceGbif).setVisibility(fiche != null && fiche.trouvee() ? View.VISIBLE : View.GONE);
        if (fiche == null) return;
        ArrayList<String> lignes = new ArrayList<>();
        lignes.add(getString(R.string.nom_botanique_recherche, fiche.nomRecherche));
        String avertissement;
        if (!fiche.trouvee()) avertissement = getString(R.string.aucun_nom_botanique);
        else {
            if (fiche.correspondance.equals("HIGHERRANK")) avertissement = getString(R.string.gbif_rang_superieur);
            else if (!fiche.correspondance.equals("EXACT")) avertissement = getString(R.string.gbif_nom_approche);
            else avertissement = getString(R.string.gbif_nom_exact);
            if (!"SPECIES".equals(fiche.rang)) avertissement += "\n" + getString(R.string.gbif_pas_espece);
            lignes.add(getString(R.string.nom_scientifique_gbif, fiche.nomScientifique));
            lignes.add(getString(R.string.rang_gbif, rang(fiche.rang)));
            lignes.add(getString(R.string.statut_gbif, statut(fiche)));
            if (fiche.synonyme) lignes.add(getString(R.string.nom_accepte_gbif, fiche.nomAccepte));
            lignes.add(getString(R.string.regne_gbif));
            if (fiche.famille != null) lignes.add(getString(R.string.famille_gbif, fiche.famille));
            if (fiche.genre != null) lignes.add(getString(R.string.genre_gbif, fiche.genre));
            lignes.add(getString(R.string.identifiant_gbif, fiche.identifiantAccepte));
            findViewById(R.id.boutonSourceGbif).setOnClickListener(v -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fiche.lienGbif()))); }
                catch (ActivityNotFoundException erreur) { Toast.makeText(this, R.string.navigateur_indisponible, Toast.LENGTH_LONG).show(); }
            });
        }
        ((TextView) findViewById(R.id.avertissementBotanique)).setText(avertissement);
        ((TextView) findViewById(R.id.ficheBotanique)).setText(android.text.TextUtils.join("\n\n", lignes));
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE);
        String source = getString(R.string.source_gbif_date, format.format(new Date(fiche.consulteeLe)));
        if (etat.copieLocale) source += "\n" + getString(R.string.copie_botanique_locale);
        ((TextView) findViewById(R.id.sourceBotanique)).setText(source);
    }

    private String rang(String valeur) {
        switch (valeur) {
            case "SPECIES": return getString(R.string.rang_espece);
            case "GENUS": return getString(R.string.rang_genre);
            case "FAMILY": return getString(R.string.rang_famille);
            case "KINGDOM": return getString(R.string.rang_regne);
            case "SUBSPECIES": return getString(R.string.rang_sous_espece);
            case "VARIETY": return getString(R.string.rang_variete);
            default: return getString(R.string.rang_autre);
        }
    }
    private String statut(FicheBotanique fiche) {
        if (fiche.synonyme) return getString(R.string.statut_synonyme);
        return getString("ACCEPTED".equals(fiche.statut) ? R.string.statut_accepte : R.string.statut_autre);
    }
    @Override public void onRequestPermissionsResult(int demande, String[] permissions, int[] resultats) {
        super.onRequestPermissionsResult(demande, permissions, resultats);
        if (demande != DEMANDE_RESEAU) return;
        if (resultats.length > 0 && resultats[0] == PackageManager.PERMISSION_GRANTED && nomEnAttente != null)
            executer(actionEnAttente);
        else ((TextView) findViewById(R.id.messageBotanique)).setText(R.string.reseau_local_refuse);
        nomEnAttente = null;
    }
    @Override protected void onSaveInstanceState(Bundle etat) {
        etat.putString("nom_attente", nomEnAttente); etat.putInt("action_attente", actionEnAttente); super.onSaveInstanceState(etat);
    }
    @Override protected void onDestroy() { if (confirmation != null) confirmation.dismiss(); super.onDestroy(); }
}
