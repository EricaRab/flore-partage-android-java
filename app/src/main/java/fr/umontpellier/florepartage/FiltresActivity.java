package fr.umontpellier.florepartage;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;

/** Saisie des critères ; Annuler laisse la recherche précédente inchangée. */
public class FiltresActivity extends AppCompatActivity {
    public static final String EXTRA_IDS = "auteurs.ids", EXTRA_PSEUDOS = "auteurs.pseudos";
    public static final String EXTRA_ESPECES = "especes.ids", EXTRA_NOMS_ESPECES = "especes.noms",
            EXTRA_GENRES = "genres.ids", EXTRA_NOMS_GENRES = "genres.noms";
    private EditText lieu, latitude, longitude, rayon;
    private Spinner choixAuteur;
    private Spinner choixEspece, choixGenre;
    private final ArrayList<String> idsEspeces = new ArrayList<>(), idsGenres = new ArrayList<>();
    private CheckBox activerDates, activerRayon;
    private final ArrayList<String> ids = new ArrayList<>();
    private String dateDebut, dateFin;
    private DatePickerDialog calendrier;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_filtres);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranFiltres), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        lieu = findViewById(R.id.champLieuRecherche);
        latitude = findViewById(R.id.champLatitudeRecherche);
        longitude = findViewById(R.id.champLongitudeRecherche);
        rayon = findViewById(R.id.champRayonRecherche);
        choixAuteur = findViewById(R.id.choixAuteur);
        choixEspece = findViewById(R.id.choixEspece); choixGenre = findViewById(R.id.choixGenre);
        activerDates = findViewById(R.id.caseDatesRecherche);
        activerRayon = findViewById(R.id.caseRayonRecherche);
        CriteresRecherche initial = CriteresRecherche.lireDepuis(getIntent());
        dateDebut = etat == null ? initial.dateDebut : etat.getString("debut");
        dateFin = etat == null ? initial.dateFin : etat.getString("fin");
        lieu.setText(initial.lieu);
        if (initial.latitude != null) latitude.setText(nombre(initial.latitude));
        if (initial.longitude != null) longitude.setText(nombre(initial.longitude));
        rayon.setText(initial.rayonKm == null ? "5" : nombre(initial.rayonKm));
        remplirAuteurs(etat == null ? initial.auteur : etat.getString("auteur"));
        remplirBotanique(choixEspece, idsEspeces, EXTRA_ESPECES, EXTRA_NOMS_ESPECES,
                etat == null ? initial.espece : etat.getString("espece"), R.string.toutes_les_especes, R.string.espece_selectionnee);
        remplirBotanique(choixGenre, idsGenres, EXTRA_GENRES, EXTRA_NOMS_GENRES,
                etat == null ? initial.genre : etat.getString("genre"), R.string.tous_les_genres, R.string.genre_selectionne);
        activerDates.setOnCheckedChangeListener((bouton, coche) -> findViewById(R.id.champsDatesRecherche).setVisibility(coche ? View.VISIBLE : View.GONE));
        activerRayon.setOnCheckedChangeListener((bouton, coche) -> findViewById(R.id.champsRayonRecherche).setVisibility(coche ? View.VISIBLE : View.GONE));
        activerDates.setChecked(initial.dateDebut != null || initial.dateFin != null);
        activerRayon.setChecked(initial.rayonKm != null);
        findViewById(R.id.champsDatesRecherche).setVisibility(activerDates.isChecked() ? View.VISIBLE : View.GONE);
        findViewById(R.id.champsRayonRecherche).setVisibility(activerRayon.isChecked() ? View.VISIBLE : View.GONE);
        findViewById(R.id.boutonDebutRecherche).setOnClickListener(v -> choisirDate(false));
        findViewById(R.id.boutonFinRecherche).setOnClickListener(v -> choisirDate(true));
        findViewById(R.id.boutonAppliquerFiltres).setOnClickListener(v -> appliquer());
        findViewById(R.id.boutonEffacerFiltres).setOnClickListener(v -> terminer(CriteresRecherche.aucun()));
        findViewById(R.id.boutonAnnulerFiltres).setOnClickListener(v -> finish());
        afficherDates();
    }

    private void remplirAuteurs(String selection) {
        ArrayList<String> sourceIds = getIntent().getStringArrayListExtra(EXTRA_IDS);
        ArrayList<String> pseudos = getIntent().getStringArrayListExtra(EXTRA_PSEUDOS);
        ArrayList<String> etiquettes = new ArrayList<>();
        ids.add(null); etiquettes.add(getString(R.string.tous_les_auteurs));
        HashMap<String, Integer> occurrences = new HashMap<>();
        if (pseudos != null) for (String pseudo : pseudos) occurrences.put(pseudo, occurrences.getOrDefault(pseudo, 0) + 1);
        if (sourceIds != null && pseudos != null && sourceIds.size() == pseudos.size()) {
            for (int i = 0; i < sourceIds.size(); i++) {
                String id = sourceIds.get(i), pseudo = pseudos.get(i);
                ids.add(id);
                etiquettes.add(occurrences.get(pseudo) > 1 ? pseudo + " (" + id.substring(0, 8) + ")" : pseudo);
            }
        }
        if (selection != null && !ids.contains(selection)) {
            ids.add(selection); etiquettes.add(getString(R.string.auteur_selectionne));
        }
        ArrayAdapter<String> adaptateur = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, etiquettes);
        adaptateur.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        choixAuteur.setAdapter(adaptateur);
        choixAuteur.setSelection(Math.max(0, ids.indexOf(selection)));
    }

    private void choisirDate(boolean fin) {
        Locale.setDefault(Locale.FRANCE);
        Calendar initiale = DatesObservation.calendrier(fin ? dateFin : dateDebut);
        ContextThemeWrapper contexte = new ContextThemeWrapper(this, R.style.Theme_FlorePartage);
        Configuration configuration = new Configuration(getResources().getConfiguration());
        configuration.setLocale(Locale.FRANCE);
        contexte.applyOverrideConfiguration(configuration);
        calendrier = new DatePickerDialog(contexte, (vue, annee, mois, jour) -> {
            String date = DatesObservation.depuisCalendrier(annee, mois, jour);
            if (fin) { dateFin = date; if (dateDebut == null) dateDebut = date; }
            else {
                if (dateFin == null || dateFin.equals(dateDebut) || dateFin.compareTo(date) < 0) dateFin = date;
                dateDebut = date;
            }
            afficherDates();
        }, initiale.get(Calendar.YEAR), initiale.get(Calendar.MONTH), initiale.get(Calendar.DAY_OF_MONTH));
        calendrier.setButton(DatePickerDialog.BUTTON_POSITIVE, getString(R.string.valider), calendrier);
        calendrier.setButton(DatePickerDialog.BUTTON_NEGATIVE, getString(R.string.annuler), calendrier);
        calendrier.show();
    }

    private void remplirBotanique(Spinner choix, ArrayList<String> cles, String extraIds, String extraNoms, String selection, int tous, int inconnu) {
        ArrayList<String> sourceIds = getIntent().getStringArrayListExtra(extraIds), sourceNoms = getIntent().getStringArrayListExtra(extraNoms);
        ArrayList<String> etiquettes = new ArrayList<>();
        cles.add(null); etiquettes.add(getString(tous));
        if (sourceIds != null && sourceNoms != null && sourceIds.size() == sourceNoms.size()) {
            cles.addAll(sourceIds); etiquettes.addAll(sourceNoms);
        }
        if (selection != null && !cles.contains(selection)) { cles.add(selection); etiquettes.add(getString(inconnu)); }
        ArrayAdapter<String> adaptateur = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, etiquettes);
        adaptateur.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        choix.setAdapter(adaptateur); choix.setSelection(Math.max(0, cles.indexOf(selection)));
    }

    private void afficherDates() {
        ((TextView) findViewById(R.id.boutonDebutRecherche)).setText(getString(R.string.borne_debut_recherche,
                dateDebut == null ? getString(R.string.date_non_renseignee) : DatesObservation.afficher(dateDebut)));
        ((TextView) findViewById(R.id.boutonFinRecherche)).setText(getString(R.string.borne_fin_recherche,
                dateFin == null ? getString(R.string.date_non_renseignee) : DatesObservation.afficher(dateFin)));
    }

    private void appliquer() {
        TextView message = findViewById(R.id.messageFiltres);
        message.setText("");
        if (activerDates.isChecked()) {
            if (dateDebut == null || dateFin == null) { message.setText(R.string.erreur_dates_recherche); return; }
            if (dateFin.compareTo(dateDebut) < 0) { message.setText(R.string.erreur_ordre_dates); return; }
        }
        Double lat = null, lon = null, km = null;
        if (activerRayon.isChecked()) {
            lat = coordonnee(latitude, 90, R.string.erreur_latitude);
            lon = coordonnee(longitude, 180, R.string.erreur_longitude);
            km = coordonnee(rayon, 20000, R.string.erreur_rayon_recherche);
            if (km != null && km <= 0) { rayon.setError(getString(R.string.erreur_rayon_recherche)); km = null; }
            if (lat == null || lon == null || km == null) return;
        }
        int position = choixAuteur.getSelectedItemPosition();
        terminer(new CriteresRecherche(lieu.getText().toString(), position < 0 ? null : ids.get(position),
                activerDates.isChecked() ? dateDebut : null, activerDates.isChecked() ? dateFin : null, lat, lon, km,
                idsEspeces.get(Math.max(0, choixEspece.getSelectedItemPosition())), idsGenres.get(Math.max(0, choixGenre.getSelectedItemPosition()))));
    }
    private Double coordonnee(EditText champ, double maximum, int erreur) {
        champ.setError(null);
        try {
            double valeur = Double.parseDouble(champ.getText().toString().trim().replace(',', '.'));
            if (Double.isFinite(valeur) && Math.abs(valeur) <= maximum) return valeur;
        } catch (NumberFormatException exception) { /* Erreur affichée sur le champ. */ }
        champ.setError(getString(erreur)); champ.requestFocus(); return null;
    }
    private void terminer(CriteresRecherche criteres) { setResult(RESULT_OK, criteres.ecrireDans(new Intent())); finish(); }
    private String nombre(Double valeur) { return java.math.BigDecimal.valueOf(valeur).stripTrailingZeros().toPlainString().replace('.', ','); }
    @Override protected void onSaveInstanceState(Bundle etat) {
        etat.putString("debut", dateDebut); etat.putString("fin", dateFin);
        etat.putString("auteur", ids.get(Math.max(0, choixAuteur.getSelectedItemPosition())));
        etat.putString("espece", idsEspeces.get(Math.max(0, choixEspece.getSelectedItemPosition())));
        etat.putString("genre", idsGenres.get(Math.max(0, choixGenre.getSelectedItemPosition())));
        super.onSaveInstanceState(etat);
    }
    @Override protected void onDestroy() { if (calendrier != null) calendrier.dismiss(); super.onDestroy(); }
}
