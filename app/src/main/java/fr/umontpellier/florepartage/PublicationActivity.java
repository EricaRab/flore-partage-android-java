package fr.umontpellier.florepartage;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/** Choix de la photo (galerie ou appareil photo) et saisie des informations. */
public class PublicationActivity extends AppCompatActivity {
    private static final int DEMANDE_PHOTO = 1;
    private static final int DEMANDE_POSITION = 2;
    private static final int DEMANDE_RESEAU = 3;
    private static final int DEMANDE_CAMERA = 4;
    private static final String ETAT_PHOTO = "photo_selectionnee";
    private static final String ETAT_CAMERA = "photo_camera";
    private static final String ETAT_CAMERAS = "photos_camera";

    private EditText champNomPlante;
    private EditText champLieu;
    private EditText champDescription;
    private EditText champLatitude;
    private EditText champLongitude;
    private EditText champAcces;
    private Button boutonDateDebut;
    private Button boutonDateFin;
    private Button boutonPosition;
    private CheckBox casePeriode;
    private CheckBox caseLieuApproximatif;
    private String dateDebut;
    private String dateFin;
    private DatePickerDialog calendrierOuvert;
    private LocalisationTelephone localisation;
    private ImageView apercuPhoto;
    private Button boutonChoisirPhoto;
    private Button boutonPrendrePhoto;
    private Button boutonVerifier;
    private EnregistrementViewModel enregistrement;
    private Uri photoSelectionnee;
    private Uri photoEnCours;
    private final ArrayList<File> fichiersCamera = new ArrayList<>();
    private File fichierCamera;
    private Uri uriCamera;
    private int numeroChargement;
    private boolean identificationEnAttente;

    @Override
    protected void onCreate(Bundle etatSauvegarde) {
        super.onCreate(etatSauvegarde);
        if (SessionUtilisateur.lire(this) == null) {
            android.widget.Toast.makeText(this, R.string.connexion_necessaire_creation,
                    android.widget.Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, CompteActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_publication);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranPublication),
                (vue, insets) -> {
                    Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
                    return insets;
                });

        champNomPlante = findViewById(R.id.champNomPlante);
        champLieu = findViewById(R.id.champLieu);
        champDescription = findViewById(R.id.champDescription);
        apercuPhoto = findViewById(R.id.apercuPhoto);
        boutonChoisirPhoto = findViewById(R.id.boutonChoisirPhoto);
        boutonPrendrePhoto = findViewById(R.id.boutonPrendrePhoto);
        boutonVerifier = findViewById(R.id.boutonVerifier);
        champLatitude = findViewById(R.id.champLatitude);
        champLongitude = findViewById(R.id.champLongitude);
        champAcces = findViewById(R.id.champAcces);
        boutonDateDebut = findViewById(R.id.boutonDateDebut);
        boutonDateFin = findViewById(R.id.boutonDateFin);
        boutonPosition = findViewById(R.id.boutonPosition);
        casePeriode = findViewById(R.id.casePeriode);
        caseLieuApproximatif = findViewById(R.id.caseLieuApproximatif);
        localisation = new LocalisationTelephone(this);
        enregistrement = new ViewModelProvider(this).get(EnregistrementViewModel.class);

        if (etatSauvegarde != null) {
            dateDebut = etatSauvegarde.getString("date_debut");
            dateFin = etatSauvegarde.getString("date_fin");
            casePeriode.setChecked(etatSauvegarde.getBoolean("periode"));
        }
        actualiserDates();
        boutonDateDebut.setOnClickListener(vue -> choisirDate(false));
        boutonDateFin.setOnClickListener(vue -> choisirDate(true));
        casePeriode.setOnCheckedChangeListener((bouton, cochee) -> actualiserDates());
        boutonPosition.setOnClickListener(vue -> demanderPosition());

        enregistrement.getResultat().observe(this, resultat -> {
            actualiserBoutons();
            if (resultat == null) return;
            if (resultat == EnregistrementViewModel.ERREUR) {
                Toast.makeText(this, R.string.erreur_enregistrement, Toast.LENGTH_LONG).show();
                enregistrement.acquitterErreur();
                nettoyerPhotosCamera(fichierCameraDe(photoSelectionnee));
            } else if (resultat > 0) {
                // La photo a déjà été copiée dans les fichiers privés de l'application.
                nettoyerPhotosCamera(null);
                Intent intention = new Intent(this, DetailObservationActivity.class);
                intention.putExtra(DetailObservationActivity.EXTRA_ID, resultat.longValue());
                startActivity(intention);
                finish();
            }
        });

        boutonChoisirPhoto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View vue) {
                choisirPhoto();
            }
        });
        boutonPrendrePhoto.setOnClickListener(vue -> prendrePhoto());

        findViewById(R.id.boutonIdentifierPlante).setOnClickListener(vue -> identifierPlante());

        boutonVerifier.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View vue) {
                verifierSaisie();
            }
        });

        findViewById(R.id.boutonRetourAccueil).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View vue) {
                finish();
            }
        });

        if (etatSauvegarde != null) {
            ArrayList<String> chemins = etatSauvegarde.getStringArrayList(ETAT_CAMERAS);
            if (chemins != null) {
                for (String chemin : chemins) {
                    File fichier = new File(chemin);
                    if (fichier.isFile() && !fichiersCamera.contains(fichier)) fichiersCamera.add(fichier);
                }
            }
            String cheminCamera = etatSauvegarde.getString(ETAT_CAMERA);
            if (cheminCamera != null) {
                File fichier = new File(cheminCamera);
                if (fichier.isFile()) {
                    try {
                        Uri adresse = FileProvider.getUriForFile(this,
                                getPackageName() + ".fichiers", fichier);
                        if (!fichiersCamera.contains(fichier)) fichiersCamera.add(fichier);
                        fichierCamera = fichier;
                        uriCamera = adresse;
                    } catch (IllegalArgumentException erreur) {
                        fichierCamera = null;
                        uriCamera = null;
                    }
                }
            }
            String adresse = etatSauvegarde.getString(ETAT_PHOTO);
            if (adresse != null) chargerPhoto(Uri.parse(adresse));
        }
    }

    private void choisirPhoto() {
        Intent intention = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intention.addCategory(Intent.CATEGORY_OPENABLE);
        intention.setType("image/*");
        intention.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intention, DEMANDE_PHOTO);
        } catch (ActivityNotFoundException erreur) {
            Toast.makeText(this, R.string.erreur_selecteur_photo, Toast.LENGTH_SHORT).show();
        }
    }

    private Uri uriCamera(File fichier) {
        return FileProvider.getUriForFile(this, getPackageName() + ".fichiers", fichier);
    }

    /** Retrouve le fichier temporaire correspondant à une photo prise avec l'appareil photo. */
    private File fichierCameraDe(Uri adresse) {
        if (adresse == null) return null;
        if (adresse.equals(uriCamera) && fichierCamera != null) return fichierCamera;
        for (File fichier : fichiersCamera) {
            try {
                if (adresse.equals(uriCamera(fichier))) return fichier;
            } catch (IllegalArgumentException erreur) {
                // Fichier supprimé ou hors du dossier partagé : rien à conserver.
            }
        }
        return null;
    }

    /** Supprime les fichiers temporaires de l'appareil photo, sauf celui encore sélectionné. */
    private void nettoyerPhotosCamera(File conserve) {
        for (int i = fichiersCamera.size() - 1; i >= 0; i--) {
            File fichier = fichiersCamera.get(i);
            if (conserve != null && fichier.equals(conserve)) continue;
            if (fichier.exists() && !fichier.delete()) {
                android.util.Log.w("PublicationActivity", "Photo temporaire non supprimée");
                continue;
            }
            fichiersCamera.remove(i);
            if (fichier.equals(fichierCamera)) {
                fichierCamera = null;
                uriCamera = null;
            }
        }
    }

    private void supprimerFichierCamera(File fichier) {
        if (fichier == null) return;
        fichiersCamera.remove(fichier);
        if (fichier.exists() && !fichier.delete()) {
            android.util.Log.w("PublicationActivity", "Photo temporaire non supprimée");
        }
        if (fichier.equals(fichierCamera)) {
            fichierCamera = null;
            uriCamera = null;
        }
    }

    /** Ouvre l'application appareil photo et écrit le cliché dans un fichier temporaire privé. */
    private void prendrePhoto() {
        File dossier = new File(getCacheDir(), "photos_camera");
        if (!dossier.isDirectory() && !dossier.mkdirs()) {
            Toast.makeText(this, R.string.erreur_photo_camera, Toast.LENGTH_SHORT).show();
            return;
        }
        File nouveau = null;
        try {
            nouveau = File.createTempFile("observation_", ".jpg", dossier);
            Uri adresse = uriCamera(nouveau);
            fichiersCamera.add(nouveau);
            fichierCamera = nouveau;
            uriCamera = adresse;
            Intent intention = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intention.putExtra(MediaStore.EXTRA_OUTPUT, uriCamera);
            intention.setClipData(ClipData.newRawUri("photo", uriCamera));
            intention.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intention, DEMANDE_CAMERA);
        } catch (IOException | ActivityNotFoundException | IllegalArgumentException erreur) {
            supprimerFichierCamera(nouveau);
            int message = erreur instanceof ActivityNotFoundException
                    ? R.string.erreur_appareil_photo : R.string.erreur_photo_camera;
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int demande, int resultat, Intent donnees) {
        super.onActivityResult(demande, resultat, donnees);
        if (demande == DEMANDE_CAMERA) {
            File fichier = fichierCamera;
            Uri adresse = uriCamera;
            if (resultat == RESULT_OK && adresse != null && fichier != null && fichier.length() > 0) {
                // Le fichier reste suivi jusqu'à la copie locale ou la fermeture de l'écran.
                chargerPhoto(adresse);
            } else {
                if (resultat == RESULT_OK) {
                    Toast.makeText(this, R.string.erreur_photo_camera, Toast.LENGTH_SHORT).show();
                }
                supprimerFichierCamera(fichier);
            }
            return;
        }
        if (demande != DEMANDE_PHOTO || resultat != RESULT_OK
                || donnees == null || donnees.getData() == null) return;

        Uri adresse = donnees.getData();
        try {
            getContentResolver().takePersistableUriPermission(adresse,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
            chargerPhoto(adresse);
        } catch (SecurityException erreur) {
            Toast.makeText(this, R.string.erreur_ouverture_photo, Toast.LENGTH_SHORT).show();
        }
    }

    private void chargerPhoto(Uri adresse) {
        photoEnCours = adresse;
        int chargement = ++numeroChargement;
        actualiserBoutons();

        // La lecture du fichier ne bloque pas les actions de l’écran.
        new Thread(() -> {
            Bitmap image = null;
            try {
                image = FichiersPhotos.lireApercu(getContentResolver(), adresse);
            } catch (IOException | SecurityException erreur) {
                // Le résultat sera traité sur le thread de l’interface.
            }
            Bitmap resultat = image;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || chargement != numeroChargement) return;
                photoEnCours = null;
                actualiserBoutons();
                if (resultat == null) {
                    if (adresse.equals(uriCamera)) supprimerFichierCamera(fichierCamera);
                    nettoyerPhotosCamera(fichierCameraDe(photoSelectionnee));
                    Toast.makeText(this, R.string.erreur_ouverture_photo, Toast.LENGTH_SHORT).show();
                    return;
                }
                photoSelectionnee = adresse;
                // Si la nouvelle photo vient de la galerie, les anciens clichés temporaires ne servent plus.
                nettoyerPhotosCamera(fichierCameraDe(adresse));
                apercuPhoto.setImageBitmap(resultat);
                apercuPhoto.setVisibility(View.VISIBLE);
            });
        }).start();
    }

    private void actualiserBoutons() {
        boolean sauvegarde = enregistrement.estEnCours();
        boolean recherchePosition = localisation.estEnCours();
        boolean disponibles = photoEnCours == null && !sauvegarde && !recherchePosition;
        boutonChoisirPhoto.setEnabled(disponibles);
        boutonPrendrePhoto.setEnabled(disponibles);
        boutonVerifier.setEnabled(disponibles);
        boutonChoisirPhoto.setText(photoEnCours == null
                ? R.string.choisir_photo : R.string.chargement_photo);
        boutonPrendrePhoto.setText(photoEnCours == null
                ? R.string.prendre_photo : R.string.chargement_photo);
        boutonVerifier.setText(sauvegarde
                ? R.string.enregistrement_en_cours : R.string.verifier_saisie);
        champNomPlante.setEnabled(!sauvegarde);
        champLieu.setEnabled(!sauvegarde);
        champDescription.setEnabled(!sauvegarde);
        champAcces.setEnabled(!sauvegarde);
        champLatitude.setEnabled(!sauvegarde && !recherchePosition);
        champLongitude.setEnabled(!sauvegarde && !recherchePosition);
        caseLieuApproximatif.setEnabled(!sauvegarde && !recherchePosition);
        casePeriode.setEnabled(!sauvegarde);
        boutonDateDebut.setEnabled(!sauvegarde);
        boutonDateFin.setEnabled(!sauvegarde);
        boutonPosition.setEnabled(!sauvegarde && !recherchePosition);
        boutonPosition.setText(recherchePosition ? R.string.recherche_position : R.string.utiliser_position);
    }

    private void actualiserDates() {
        ((android.widget.TextView) findViewById(R.id.libelleDateDebut)).setText(
                casePeriode.isChecked() ? R.string.date_debut : R.string.date_observation);
        boutonDateDebut.setText(dateDebut == null ? getString(R.string.choisir_date)
                : DatesObservation.afficher(dateDebut));
        boutonDateFin.setText(dateFin == null ? getString(R.string.choisir_date_fin)
                : DatesObservation.afficher(dateFin));
        findViewById(R.id.groupeDateFin).setVisibility(casePeriode.isChecked() ? View.VISIBLE : View.GONE);
    }

    private void choisirDate(boolean fin) {
        // Certains composants de DatePicker lisent aussi la locale Java du processus.
        Locale.setDefault(Locale.FRANCE);
        Calendar initiale = DatesObservation.calendrier(fin ? dateFin : dateDebut);
        // Le calendrier fait partie de notre interface : ses mois et boutons restent français.
        ContextThemeWrapper contexteFrancais = new ContextThemeWrapper(this, R.style.Theme_FlorePartage);
        Configuration configuration = new Configuration(getResources().getConfiguration());
        configuration.setLocale(Locale.FRANCE);
        contexteFrancais.applyOverrideConfiguration(configuration);
        calendrierOuvert = new DatePickerDialog(contexteFrancais, (vue, annee, mois, jour) -> {
            String date = DatesObservation.depuisCalendrier(annee, mois, jour);
            if (fin) dateFin = date;
            else dateDebut = date;
            actualiserDates();
        }, initiale.get(Calendar.YEAR), initiale.get(Calendar.MONTH), initiale.get(Calendar.DAY_OF_MONTH));
        calendrierOuvert.getDatePicker().setMaxDate(System.currentTimeMillis());
        calendrierOuvert.setButton(DatePickerDialog.BUTTON_POSITIVE, getString(R.string.valider), calendrierOuvert);
        calendrierOuvert.setButton(DatePickerDialog.BUTTON_NEGATIVE, getString(R.string.annuler), calendrierOuvert);
        calendrierOuvert.show();
    }

    private boolean permissionPosition(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void demanderPosition() {
        if (permissionPosition(Manifest.permission.ACCESS_FINE_LOCATION)
                || permissionPosition(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            chercherPosition();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, DEMANDE_POSITION);
        }
    }

    private void identifierPlante() {
        Uri photo = photoEnCours == null ? photoSelectionnee : photoEnCours;
        if (photo == null) {
            Toast.makeText(this, R.string.identification_photo_requise, Toast.LENGTH_LONG).show();
            return;
        }
        if (SessionUtilisateur.lire(this) == null) {
            Toast.makeText(this, R.string.identification_connexion, Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, CompteActivity.class));
            return;
        }
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            identificationEnAttente = true;
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU);
            return;
        }
        lancerIdentification();
    }

    private void lancerIdentification() {
        Uri photo = photoEnCours == null ? photoSelectionnee : photoEnCours;
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (photo == null || session == null) return;
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) {
            ((TextView) findViewById(R.id.messageIdentification)).setText(R.string.configurer_serveur_compte);
            findViewById(R.id.messageIdentification).setVisibility(View.VISIBLE);
            return;
        }
        Button bouton = findViewById(R.id.boutonIdentifierPlante);
        TextView message = findViewById(R.id.messageIdentification);
        bouton.setEnabled(false); bouton.setText(R.string.identification_en_cours);
        message.setText(R.string.identification_en_cours); message.setVisibility(View.VISIBLE);
        new Thread(() -> {
            ArrayList<CandidatIdentification> candidats = new ArrayList<>();
            String erreur = null;
            try {
                byte[] octets = FichiersPhotos.preparerPourIdentification(this, photo);
                JSONArray liste = new ServeurApi(adresse).identifier(octets, session);
                for (int i = 0; i < liste.length(); i++)
                    candidats.add(CandidatIdentification.depuisJson(liste.getJSONObject(i)));
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.identification_erreur);
            }
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                bouton.setEnabled(true); bouton.setText(R.string.identifier_plante);
                if (messageErreur != null) {
                    message.setText(messageErreur); message.setVisibility(View.VISIBLE); return;
                }
                if (candidats.isEmpty()) {
                    message.setText(R.string.identification_aucune); message.setVisibility(View.VISIBLE); return;
                }
                String[] libelles = new String[candidats.size()];
                for (int i = 0; i < candidats.size(); i++) {
                    CandidatIdentification candidat = candidats.get(i);
                    StringBuilder libelle = new StringBuilder(candidat.nomScientifique)
                            .append(" — ").append(Math.round(candidat.score * 100)).append(" %");
                    if (!candidat.nomCommun.isEmpty()) libelle.append(" (").append(candidat.nomCommun).append(")");
                    if (!candidat.famille.isEmpty()) libelle.append(" · ").append(candidat.famille);
                    libelles[i] = libelle.toString();
                }
                message.setVisibility(View.GONE);
                new AlertDialog.Builder(this)
                        .setTitle(R.string.identification_titre)
                        .setItems(libelles, (dialogue, position) -> {
                            CandidatIdentification candidat = candidats.get(position);
                            champNomPlante.setText(candidat.nomScientifique);
                            champNomPlante.setError(null);
                            message.setText(getString(R.string.identification_nom_rempli, candidat.nomScientifique));
                            message.setVisibility(View.VISIBLE);
                        })
                        .setNegativeButton(R.string.annuler, null)
                        .show();
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int demande, String[] permissions, int[] autorisations) {
        super.onRequestPermissionsResult(demande, permissions, autorisations);
        if (demande == DEMANDE_RESEAU) {
            if (autorisations.length > 0 && autorisations[0] == PackageManager.PERMISSION_GRANTED
                    && identificationEnAttente) {
                identificationEnAttente = false;
                lancerIdentification();
            } else if (autorisations.length == 0 || autorisations[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.reseau_local_refuse, Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (demande != DEMANDE_POSITION) return;
        if (permissionPosition(Manifest.permission.ACCESS_FINE_LOCATION)
                || permissionPosition(Manifest.permission.ACCESS_COARSE_LOCATION)) chercherPosition();
        else Toast.makeText(this, R.string.position_refusee, Toast.LENGTH_LONG).show();
    }

    private void chercherPosition() {
        localisation.chercher(new LocalisationTelephone.Reception() {
            @Override
            public void surPosition(android.location.Location position) {
                champLatitude.setText(String.format(Locale.FRANCE, "%.6f", position.getLatitude()));
                champLongitude.setText(String.format(Locale.FRANCE, "%.6f", position.getLongitude()));
                if (!permissionPosition(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    caseLieuApproximatif.setChecked(true);
                    Toast.makeText(PublicationActivity.this, R.string.position_approximative, Toast.LENGTH_LONG).show();
                }
                actualiserBoutons();
            }

            @Override
            public void surErreur(int message) {
                Toast.makeText(PublicationActivity.this, message, Toast.LENGTH_LONG).show();
                actualiserBoutons();
            }
        });
        actualiserBoutons();
    }

    @Override
    protected void onStop() {
        localisation.annuler();
        actualiserBoutons();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (calendrierOuvert != null) calendrierOuvert.dismiss();
        if (isFinishing() && !isChangingConfigurations() && !enregistrement.estEnCours()
                && !fichiersCamera.isEmpty()) {
            nettoyerPhotosCamera(null);
        }
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle etat) {
        Uri adresse = photoEnCours == null ? photoSelectionnee : photoEnCours;
        if (adresse != null) etat.putString(ETAT_PHOTO, adresse.toString());
        if (fichierCamera != null) etat.putString(ETAT_CAMERA, fichierCamera.getAbsolutePath());
        ArrayList<String> chemins = new ArrayList<>();
        for (File fichier : fichiersCamera) chemins.add(fichier.getAbsolutePath());
        etat.putStringArrayList(ETAT_CAMERAS, chemins);
        etat.putString("date_debut", dateDebut);
        etat.putString("date_fin", dateFin);
        etat.putBoolean("periode", casePeriode.isChecked());
        super.onSaveInstanceState(etat);
    }

    private void verifierSaisie() {
        String nomPlante = champNomPlante.getText().toString().trim();
        String lieu = champLieu.getText().toString().trim();
        String description = champDescription.getText().toString().trim();
        champNomPlante.setError(null);
        champLieu.setError(null);
        champLatitude.setError(null);
        champLongitude.setError(null);

        if (photoSelectionnee == null) {
            Toast.makeText(this, R.string.erreur_photo_absente, Toast.LENGTH_SHORT).show();
            return;
        }
        if (nomPlante.isEmpty()) {
            champNomPlante.setError(getString(R.string.erreur_nom_plante));
            champNomPlante.requestFocus();
            return;
        }
        if (lieu.isEmpty()) {
            champLieu.setError(getString(R.string.erreur_lieu));
            champLieu.requestFocus();
            return;
        }
        if (dateDebut == null || (casePeriode.isChecked() && dateFin == null)) {
            Toast.makeText(this, R.string.erreur_date_absente, Toast.LENGTH_LONG).show();
            return;
        }
        String fin = casePeriode.isChecked() ? dateFin : dateDebut;
        if (fin.compareTo(dateDebut) < 0) {
            Toast.makeText(this, R.string.erreur_ordre_dates, Toast.LENGTH_LONG).show();
            return;
        }
        Double latitude = lireCoordonnee(champLatitude, 90, R.string.erreur_latitude);
        Double longitude = lireCoordonnee(champLongitude, 180, R.string.erreur_longitude);
        if (latitude == null || longitude == null) return;
        boolean approximatif = caseLieuApproximatif.isChecked();
        if (approximatif) {
            latitude = Math.round(latitude * 100) / 100.0;
            longitude = Math.round(longitude * 100) / 100.0;
        }
        InformationsObservation informations = new InformationsObservation(nomPlante, lieu,
                description, dateDebut, fin, latitude, longitude, approximatif,
                champAcces.getText().toString().trim());
        String date = dateDebut.equals(fin) ? DatesObservation.afficher(dateDebut)
                : getString(R.string.periode_observation, DatesObservation.afficher(dateDebut),
                        DatesObservation.afficher(fin));
        String coordonnees = String.format(Locale.FRANCE, approximatif ? "%.2f ; %.2f" : "%.6f ; %.6f",
                latitude, longitude);
        new AlertDialog.Builder(this)
                .setTitle(R.string.titre_recapitulatif)
                .setMessage(getString(R.string.recapitulatif_observation,
                        nomPlante, lieu, description.isEmpty()
                                ? getString(R.string.description_non_renseignee) : description,
                        date, coordonnees, getString(approximatif ? R.string.lieu_approximatif : R.string.lieu_precis),
                        informations.getIndicationsAcces().isEmpty() ? getString(R.string.acces_non_renseigne)
                                : informations.getIndicationsAcces()))
                .setPositiveButton(R.string.enregistrer, (dialogue, bouton) ->
                        enregistrement.enregistrer(getApplicationContext(), photoSelectionnee,
                                informations))
                .setNegativeButton(R.string.modifier_saisie, null)
                .show();
    }

    private Double lireCoordonnee(EditText champ, int limite, int messageErreur) {
        try {
            double valeur = Double.parseDouble(champ.getText().toString().trim().replace(',', '.'));
            if (!Double.isNaN(valeur) && !Double.isInfinite(valeur)
                    && valeur >= -limite && valeur <= limite) return valeur;
        } catch (NumberFormatException erreur) {
            // Une valeur absente ou mal formée reçoit le même message que la valeur hors limites.
        }
        champ.setError(getString(messageErreur));
        champ.requestFocus();
        return null;
    }
}
