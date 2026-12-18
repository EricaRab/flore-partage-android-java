package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import java.util.ArrayList;
import java.util.Locale;

/** Le ViewModel garde les données ; cette activité gère la navigation et leur présentation. */
public class FilPublicActivity extends AppCompatActivity {
    private static final int DEMANDE_RESEAU = 6;
    private static final int INITIALISER = 0, ACTUALISER = 1, SUITE = 2, APPLIQUER = 3;
    private FilPublicViewModel modele;
    private PublicationsAdapter adaptateur;
    private PublicationsAdapter adaptateurGrille;
    private String adresseAffichee;
    private long graineAffichee;
    private boolean grille;
    private int actionEnAttente;
    private boolean permissionEnAttente;
    private CriteresRecherche criteresEnAttente = CriteresRecherche.aucun();
    private LocalisationTelephone localisation;
    private long totalToutes = -1;
    private final ActivityResultLauncher<String[]> choixPosition = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), resultats -> {
                if (resultats.containsValue(true)) filtrerAutour();
                else afficherMessageFil(R.string.position_refusee);
            });
    private final ActivityResultLauncher<Intent> choixFiltres = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), resultat -> {
                if (resultat.getResultCode() == RESULT_OK && resultat.getData() != null)
                    demander(APPLIQUER, CriteresRecherche.lireDepuis(resultat.getData()));
            });

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_fil_public);
        BarreNavigation.installer(this, R.id.navFil);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranFilPublic), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        modele = new ViewModelProvider(this).get(FilPublicViewModel.class);
        modele.getEtat().observe(this, this::afficher);
        ((ListView) findViewById(R.id.listePublique)).setOnItemClickListener((parent, vue, position, id) -> {
            if (adaptateur != null && position < adaptateur.getCount()) ouvrirDetail(adaptateur.getItem(position).getId());
        });
        ((GridView) findViewById(R.id.grillePublique)).setOnItemClickListener((parent, vue, position, id) -> {
            if (adaptateurGrille != null && position < adaptateurGrille.getCount()) ouvrirDetail(adaptateurGrille.getItem(position).getId());
        });
        findViewById(R.id.boutonVueFil).setOnClickListener(v -> { grille = false; appliquerVue(); });
        findViewById(R.id.boutonVueGrille).setOnClickListener(v -> { grille = true; appliquerVue(); });
        findViewById(R.id.boutonActualiserFil).setOnClickListener(v -> demander(ACTUALISER, modele.getEtat().getValue().criteres));
        findViewById(R.id.boutonSuiteFil).setOnClickListener(v -> demander(SUITE, modele.getEtat().getValue().criteres));
        findViewById(R.id.boutonRetourFil).setOnClickListener(v -> finish());
        findViewById(R.id.boutonFiltres).setOnClickListener(v -> ouvrirFiltres());
        findViewById(R.id.piluleToutes).setOnClickListener(v -> demander(APPLIQUER, CriteresRecherche.aucun()));
        findViewById(R.id.piluleMesObservations).setOnClickListener(v -> filtrerMesPublications());
        findViewById(R.id.piluleAutour).setOnClickListener(v -> filtrerAutour());
        findViewById(R.id.boutonCarte).setOnClickListener(v -> {
            FilPublicViewModel.Etat etatActuel = modele.getEtat().getValue();
            startActivity(etatActuel.criteres.ecrireDans(new Intent(this, CarteActivity.class)));
        });
        if (etat != null) {
            permissionEnAttente = etat.getBoolean("permission_attente");
            actionEnAttente = etat.getInt("action_attente", INITIALISER);
            Bundle valeurs = etat.getBundle("criteres_attente");
            if (valeurs != null) criteresEnAttente = CriteresRecherche.lireDepuis(new Intent().putExtras(valeurs));
            grille = etat.getBoolean("vue_grille");
        }
        appliquerVue();
        if (!permissionEnAttente) demander(INITIALISER, CriteresRecherche.lireDepuis(getIntent()));
    }

    private void demander(int action, CriteresRecherche criteres) {
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            actionEnAttente = action; criteresEnAttente = criteres; permissionEnAttente = true;
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU);
            return;
        }
        executer(action, criteres);
    }
    private void executer(int action, CriteresRecherche criteres) {
        if (action == INITIALISER) modele.initialiser(this, criteres);
        else if (action == ACTUALISER) modele.actualiser(this);
        else if (action == SUITE) modele.suite(this);
        else modele.appliquer(this, criteres);
    }

    private void ouvrirFiltres() {
        FilPublicViewModel.Etat etat = modele.getEtat().getValue();
        Intent intention = etat.criteres.ecrireDans(new Intent(this, FiltresActivity.class));
        ArrayList<String> ids = new ArrayList<>(), pseudos = new ArrayList<>();
        for (AuteurPublic auteur : etat.auteurs) { ids.add(auteur.id); pseudos.add(auteur.pseudo); }
        intention.putStringArrayListExtra(FiltresActivity.EXTRA_IDS, ids);
        intention.putStringArrayListExtra(FiltresActivity.EXTRA_PSEUDOS, pseudos);
        ArrayList<String> especes = new ArrayList<>(), noms = new ArrayList<>();
        java.util.TreeMap<String, String> genres = new java.util.TreeMap<>();
        for (ChoixBotanique choix : etat.botaniques) {
            especes.add(choix.identifiant); noms.add(choix.nomScientifique);
            if (choix.identifiantGenre != null) genres.put(choix.identifiantGenre, choix.genre);
        }
        intention.putStringArrayListExtra(FiltresActivity.EXTRA_ESPECES, especes).putStringArrayListExtra(FiltresActivity.EXTRA_NOMS_ESPECES, noms)
                .putStringArrayListExtra(FiltresActivity.EXTRA_GENRES, new ArrayList<>(genres.keySet()))
                .putStringArrayListExtra(FiltresActivity.EXTRA_NOMS_GENRES, new ArrayList<>(genres.values()));
        choixFiltres.launch(intention);
    }

    /** « Mes publications » : mes observations envoyées au serveur (pas les brouillons du carnet). */
    private void filtrerMesPublications() {
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (session == null) {
            Toast.makeText(this, R.string.filtre_mes_observations_connexion, Toast.LENGTH_SHORT).show();
            return;
        }
        demander(APPLIQUER, new CriteresRecherche("", session.getId(), null, null, null, null, null));
    }

    private void filtrerAutour() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            choixPosition.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        if (localisation == null) localisation = new LocalisationTelephone(this);
        afficherMessageFil(R.string.autour_de_moi_recherche);
        localisation.chercher(new LocalisationTelephone.Reception() {
            @Override public void surPosition(android.location.Location position) {
                demander(APPLIQUER, new CriteresRecherche("", null, null, null,
                        position.getLatitude(), position.getLongitude(), 5.0));
            }

            @Override public void surErreur(int message) { afficherMessageFil(message); }
        });
    }

    private void afficherMessageFil(int texte) {
        TextView message = findViewById(R.id.messageFilPublic);
        message.setText(texte);
        message.setVisibility(View.VISIBLE);
    }

    /** Colore la pilule correspondant au filtre actif. */
    private void mettreAJourPilules(CriteresRecherche criteres) {
        boolean toutes = criteres.estVide();
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        boolean mesPublications = session != null && session.getId().equals(criteres.auteur)
                && criteres.latitude == null && criteres.longitude == null;
        boolean autour = criteres.latitude != null && criteres.longitude != null && criteres.rayonKm != null;
        stylerPilule(findViewById(R.id.piluleToutes), toutes);
        stylerPilule(findViewById(R.id.piluleMesObservations), mesPublications);
        stylerPilule(findViewById(R.id.piluleAutour), autour);
    }

    private void stylerPilule(TextView pilule, boolean actif) {
        pilule.setBackgroundResource(actif ? R.drawable.moderne_pilule_active : R.drawable.moderne_pilule_inactive);
        pilule.setTextColor(getColor(actif ? R.color.blanc : R.color.foret_700));
    }

    private void afficher(FilPublicViewModel.Etat etat) {
        if (!etat.adresse.isEmpty() && (adaptateur == null || !etat.adresse.equals(adresseAffichee) || etat.graine != graineAffichee)) {
            if (adaptateur != null) adaptateur.close();
            if (adaptateurGrille != null) adaptateurGrille.close();
            adaptateur = new PublicationsAdapter(this, etat.adresse);
            adaptateurGrille = new PublicationsAdapter(this, etat.adresse, R.layout.ligne_publication_grille);
            adaptateur.setOuverture(observation -> ouvrirDetail(observation.getId()));
            adaptateurGrille.setOuverture(observation -> ouvrirDetail(observation.getId()));
            adresseAffichee = etat.adresse; graineAffichee = etat.graine;
            ((ListView) findViewById(R.id.listePublique)).setAdapter(adaptateur);
            ((GridView) findViewById(R.id.grillePublique)).setAdapter(adaptateurGrille);
        }
        if (adaptateur != null) for (ObservationPublique observation : etat.observations) {
            adaptateur.ajouter(observation);
            if (adaptateurGrille != null) adaptateurGrille.ajouter(observation);
        }
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        boolean mesPublications = session != null && session.getId().equals(etat.criteres.auteur);
        if (adaptateur != null) {
            adaptateur.setMasquerAuteur(mesPublications);
            if (adaptateurGrille != null) adaptateurGrille.setMasquerAuteur(mesPublications);
        }
        findViewById(R.id.boutonActualiserFil).setEnabled(!etat.enCours);
        findViewById(R.id.boutonFiltres).setEnabled(!etat.enCours);
        findViewById(R.id.boutonCarte).setEnabled(!etat.enCours);
        findViewById(R.id.boutonSuiteFil).setEnabled(!etat.enCours);
        findViewById(R.id.boutonSuiteFil).setVisibility(etat.suite ? View.VISIBLE : View.GONE);
        TextView message = findViewById(R.id.messageFilPublic);
        if (etat.enCours) message.setText(R.string.chargement_observations);
        else if (!etat.erreur.isEmpty()) message.setText(etat.erreur);
        else message.setText(etat.criteres.estVide() ? R.string.aucune_observation_publique : R.string.aucun_resultat_recherche);
        message.setVisibility(etat.enCours || !etat.erreur.isEmpty() || etat.observations.isEmpty() ? View.VISIBLE : View.GONE);
        TextView resume = findViewById(R.id.resumeRecherche);
        String description = mesPublications ? "" : decrire(etat);
        resume.setText(description);
        resume.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
        if (etat.page >= 0 && etat.criteres.estVide()) totalToutes = etat.total;
        ((TextView) findViewById(R.id.piluleToutes)).setText(totalToutes < 0
                ? getString(R.string.toutes) : getString(R.string.toutes_avec_nombre, totalToutes));
        mettreAJourPilules(etat.criteres);
    }

    private String decrire(FilPublicViewModel.Etat etat) {
        CriteresRecherche c = etat.criteres;
        ArrayList<String> lignes = new ArrayList<>();
        if (c.espece != null) {
            String nom = getString(R.string.espece_selectionnee);
            for (ChoixBotanique choix : etat.botaniques) if (choix.identifiant.equals(c.espece)) nom = choix.nomScientifique;
            lignes.add(getString(R.string.resume_espece, nom));
        }
        if (c.genre != null) {
            String nom = getString(R.string.genre_selectionne);
            for (ChoixBotanique choix : etat.botaniques) if (c.genre.equals(choix.identifiantGenre)) nom = choix.genre;
            lignes.add(getString(R.string.resume_genre, nom));
        }
        if (!c.lieu.isEmpty()) lignes.add(getString(R.string.resume_lieu_recherche, c.lieu));
        if (c.auteur != null) {
            String pseudo = getString(R.string.auteur_selectionne);
            for (AuteurPublic auteur : etat.auteurs) if (c.auteur.equals(auteur.id)) pseudo = auteur.pseudo;
            lignes.add(getString(R.string.auteur_observation, pseudo));
        }
        if (c.dateDebut != null && c.dateFin != null) lignes.add(c.dateDebut.equals(c.dateFin)
                ? getString(R.string.resume_date_recherche, DatesObservation.afficher(c.dateDebut))
                : getString(R.string.periode_observation, DatesObservation.afficher(c.dateDebut), DatesObservation.afficher(c.dateFin)));
        if (c.rayonKm != null) lignes.add(getString(R.string.resume_rayon_recherche, nombre(c.rayonKm), nombre(c.latitude), nombre(c.longitude)));
        return android.text.TextUtils.join("\n", lignes);
    }
    private String nombre(Double valeur) { return java.math.BigDecimal.valueOf(valeur).setScale(5, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ','); }

    private void appliquerVue() {
        findViewById(R.id.listePublique).setVisibility(grille ? View.GONE : View.VISIBLE);
        findViewById(R.id.grillePublique).setVisibility(grille ? View.VISIBLE : View.GONE);
        findViewById(R.id.boutonVueFil).setBackgroundResource(grille ? 0 : R.drawable.moderne_segment_actif);
        findViewById(R.id.boutonVueGrille).setBackgroundResource(grille ? R.drawable.moderne_segment_actif : 0);
    }

    private void ouvrirDetail(String id) {
        startActivity(new Intent(this, DetailPublicActivity.class).putExtra(DetailPublicActivity.EXTRA_ID, id));
    }

    @Override public void onRequestPermissionsResult(int demande, String[] permissions, int[] resultats) {
        super.onRequestPermissionsResult(demande, permissions, resultats);
        if (demande != DEMANDE_RESEAU) return;
        permissionEnAttente = false;
        if (resultats.length > 0 && resultats[0] == PackageManager.PERMISSION_GRANTED) executer(actionEnAttente, criteresEnAttente);
        else ((TextView) findViewById(R.id.messageFilPublic)).setText(R.string.reseau_local_refuse);
    }
    @Override protected void onSaveInstanceState(Bundle etat) {
        etat.putBoolean("permission_attente", permissionEnAttente); etat.putInt("action_attente", actionEnAttente);
        etat.putBundle("criteres_attente", criteresEnAttente.ecrireDans(new Intent()).getExtras());
        etat.putBoolean("vue_grille", grille);
        super.onSaveInstanceState(etat);
    }
    @Override protected void onDestroy() {
        if (adaptateur != null) adaptateur.close();
        if (adaptateurGrille != null) adaptateurGrille.close();
        super.onDestroy();
    }
}
