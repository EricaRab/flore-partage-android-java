package fr.umontpellier.florepartage;

import android.database.sqlite.SQLiteException;
import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * Détail d'une observation locale : publication, suppression définitive, audio et association botanique.
 */
public class DetailObservationActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "identifiant_observation";
    private static final int DEMANDE_RESEAU = 5;
    private PublicationServeurViewModel publication;
    private int numeroChargement;
    private MediaRecorder enregistreurAudio;
    private MediaPlayer lecteurAudio;
    private java.io.File fichierAudioTemporaire;
    private boolean enregistrementAudio;
    private long observationId;
    private boolean publicationExistante;
    private String groupeSelectionneId, groupeSelectionneNom;
    private boolean descriptionComplete;
    private final Handler minuterieAudio = new Handler(Looper.getMainLooper());
    private final Runnable arretAutomatiqueAudio = () -> arreterEnregistrementAudio(true);
    private final ActivityResultLauncher<String> permissionMicro = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), accordee -> {
                if (accordee) demarrerEnregistrementAudio();
                else afficherMessageAudio(R.string.audio_micro_refuse);
            });
    private final ActivityResultLauncher<Intent> choixEspece = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), resultat -> {
        if (resultat.getResultCode() == RESULT_OK) {
            publication.oublierResultat(); chargerObservation(getIntent().getLongExtra(EXTRA_ID, -1));
        }
    });

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_detail_observation);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranDetail),
                (vue, insets) -> {
                    Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
                    return insets;
                });
        findViewById(R.id.boutonRetourDetail).setOnClickListener(vue -> finish());
        findViewById(R.id.boutonSupprimerObservation).setOnClickListener(vue -> confirmerSuppression());
        publication = new ViewModelProvider(this).get(PublicationServeurViewModel.class);
        publication.getEtat().observe(this, resultat -> {
            ((TextView) findViewById(R.id.messagePublication)).setText(resultat.message);
            findViewById(R.id.boutonPublier).setEnabled(!resultat.enCours);
            findViewById(R.id.boutonBotanique).setEnabled(!resultat.enCours);
            findViewById(R.id.boutonVoirPublication).setVisibility(resultat.publication == null ? View.GONE : View.VISIBLE);
            if (resultat.publication != null) findViewById(R.id.boutonVoirPublication).setOnClickListener(vue -> {
                Intent intention = new Intent(this, DetailPublicActivity.class);
                intention.putExtra(DetailPublicActivity.EXTRA_ID, resultat.publication.getId());
                startActivity(intention);
            });
            if (resultat.publication != null) {
                publicationExistante = true;
                mettreAJourAudio();
            }
        });
        findViewById(R.id.boutonPublier).setOnClickListener(vue -> publier());
        findViewById(R.id.boutonVoirDescription).setOnClickListener(vue -> basculerDescription());
        installerBoutonDescription();
        findViewById(R.id.boutonGroupePublication).setOnClickListener(vue -> choisirGroupePublication());
        findViewById(R.id.boutonEnregistrerAudio).setOnClickListener(vue -> {
            if (enregistrementAudio) arreterEnregistrementAudio(false);
            else demanderEnregistrementAudio();
        });
        findViewById(R.id.boutonEcouterAudioLocal).setOnClickListener(vue -> ecouterAudioLocal());
        findViewById(R.id.boutonSupprimerAudio).setOnClickListener(vue -> supprimerAudioLocal());
        chargerObservation(getIntent().getLongExtra(EXTRA_ID, -1));
    }

    private void publier() {
        if (SessionUtilisateur.lire(this) == null) {
            startActivity(new Intent(this, CompteActivity.class));
            return;
        }
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, DEMANDE_RESEAU);
            return;
        }
        publication.publier(this, getIntent().getLongExtra(EXTRA_ID, -1), groupeSelectionneId);
    }

    private void choisirGroupePublication() {
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        if (session == null) {
            startActivity(new Intent(this, CompteActivity.class));
            return;
        }
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this)); }
        catch (IllegalArgumentException erreur) {
            ((TextView) findViewById(R.id.messagePublication)).setText(R.string.configurer_serveur_compte);
            return;
        }
        TextView message = findViewById(R.id.messagePublication);
        message.setText(R.string.groupe_chargement);
        new Thread(() -> {
            ArrayList<GroupePublic> groupes = new ArrayList<>();
            String erreur = null;
            try {
                JSONArray liste = new ServeurApi(adresse).listerGroupes(session);
                for (int i = 0; i < liste.length(); i++) {
                    GroupePublic groupe = GroupePublic.depuisJson(liste.getJSONObject(i));
                    if (groupe.membre) groupes.add(groupe);
                }
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.groupe_erreur); }
            String resultatErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (resultatErreur != null) { message.setText(resultatErreur); return; }
                String[] choix = new String[groupes.size() + 1];
                choix[0] = getString(R.string.groupe_publication_public);
                for (int i = 0; i < groupes.size(); i++) choix[i + 1] = groupes.get(i).nom;
                new AlertDialog.Builder(this)
                        .setTitle(R.string.destination_publication)
                        .setItems(choix, (dialogue, position) -> {
                            if (position == 0) {
                                groupeSelectionneId = null; groupeSelectionneNom = null;
                            } else {
                                GroupePublic groupe = groupes.get(position - 1);
                                groupeSelectionneId = groupe.id; groupeSelectionneNom = groupe.nom;
                            }
                            ((Button) findViewById(R.id.boutonGroupePublication)).setText(groupeSelectionneId == null
                                    ? getString(R.string.destination_publique)
                                    : getString(R.string.destination_groupe, groupeSelectionneNom));
                            ((TextView) findViewById(R.id.informationPublication)).setText(groupeSelectionneId == null
                                    ? getString(R.string.information_publication)
                                    : getString(R.string.information_publication_groupe, groupeSelectionneNom));
                        })
                        .setNegativeButton(R.string.annuler, null)
                        .show();
            });
        }).start();
    }

    @Override public void onRequestPermissionsResult(int demande, String[] permissions, int[] resultats) {
        super.onRequestPermissionsResult(demande, permissions, resultats);
        if (demande != DEMANDE_RESEAU) return;
        if (resultats.length > 0 && resultats[0] == PackageManager.PERMISSION_GRANTED) publier();
        else ((TextView) findViewById(R.id.messagePublication)).setText(R.string.reseau_local_refuse);
    }

    private void chargerObservation(long id) {
        int numero = ++numeroChargement;
        new Thread(() -> {
            Observation observation;
            EspeceDeclaree espece = null;
            boolean especeIllisible = false;
            boolean publiee = false;
            try (BaseObservations base = new BaseObservations(getApplicationContext())) {
                observation = base.chercher(id);
                publiee = base.aPublication(id);
                try { espece = base.lireEspece(id); }
                catch (org.json.JSONException erreur) { especeIllisible = true; }
            } catch (SQLiteException erreur) {
                afficherErreur(R.string.erreur_lecture_observations);
                return;
            }
            if (observation == null) {
                afficherErreur(R.string.observation_introuvable);
                return;
            }
            Bitmap image = null;
            try {
                File photo = new File(getFilesDir(), observation.getNomPhoto());
                image = FichiersPhotos.lireApercu(getContentResolver(), Uri.fromFile(photo));
            } catch (IOException | SecurityException erreur) {
                // Les informations restent lisibles même si la photo est absente ou abîmée.
            }
            Bitmap apercu = image;
            EspeceDeclaree choix = espece;
            boolean erreurEspece = especeIllisible;
            boolean dejaPubliee = publiee;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || numero != numeroChargement) return;
                afficherObservation(observation, apercu, choix, dejaPubliee);
                if (erreurEspece) ((TextView) findViewById(R.id.detailEspece)).setText(R.string.erreur_donnees_espece);
            });
        }).start();
    }

    private void afficherObservation(Observation observation, Bitmap image, EspeceDeclaree espece, boolean publiee) {
        observationId = observation.getId();
        publicationExistante = publiee;
        InformationsObservation informations = observation.getInformations();
        AffichageObservation.afficher(this, informations, image);
        descriptionComplete = false;
        TextView description = findViewById(R.id.detailDescription);
        description.setMaxLines(4);
        description.setEllipsize(TextUtils.TruncateAt.END);
        TextView voirDescription = findViewById(R.id.boutonVoirDescription);
        voirDescription.setText(R.string.voir_plus);
        voirDescription.setVisibility(View.GONE);
        description.requestLayout();
        AffichageObservation.afficherEspece(this, espece, false);
        findViewById(R.id.sectionAudioLocale).setVisibility(View.VISIBLE);
        findViewById(R.id.boutonSupprimerObservation).setVisibility(View.VISIBLE);
        mettreAJourAudio();
        findViewById(R.id.boutonBotanique).setVisibility(View.VISIBLE);
        findViewById(R.id.boutonBotanique).setOnClickListener(v -> choixEspece.launch(new Intent(this, BotaniqueActivity.class)
                .putExtra(BotaniqueActivity.EXTRA_NOM, espece == null ? informations.getNomPlante() : espece.nomScientifique)
                .putExtra(BotaniqueActivity.EXTRA_LOCAL, observation.getId()).putExtra(BotaniqueActivity.EXTRA_RETIRER, espece != null)));
        DateFormat format = DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE);
        ((TextView) findViewById(R.id.detailEnregistreeLe)).setText(getString(
                R.string.enregistree_le, format.format(new Date(observation.getEnregistreeLe()))));
        findViewById(R.id.actionsPublication).setVisibility(View.VISIBLE);
        boolean complete = informations.getDateDebut() != null && informations.getDateFin() != null
                && informations.getLatitude() != null && informations.getLongitude() != null && informations.getLieuApproximatif() != null;
        findViewById(R.id.boutonPublier).setVisibility(complete ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.informationPublication)).setText(complete
                ? R.string.information_publication : R.string.observation_ancienne_incomplete);
        ((Button) findViewById(R.id.boutonGroupePublication)).setText(groupeSelectionneId == null
                ? getString(R.string.destination_publique)
                : getString(R.string.destination_groupe, groupeSelectionneNom));

    }

    /** Déplie ou replie une description longue. */
    private void basculerDescription() {
        descriptionComplete = !descriptionComplete;
        TextView description = findViewById(R.id.detailDescription);
        TextView bouton = findViewById(R.id.boutonVoirDescription);
        description.setMaxLines(descriptionComplete ? Integer.MAX_VALUE : 4);
        description.setEllipsize(descriptionComplete ? null : TextUtils.TruncateAt.END);
        bouton.setText(descriptionComplete ? R.string.voir_moins : R.string.voir_plus);
        description.requestLayout();
    }

    /** Affiche « Voir plus » seulement si le texte est réellement coupé, après la mise en page. */
    private void installerBoutonDescription() {
        TextView description = findViewById(R.id.detailDescription);
        TextView bouton = findViewById(R.id.boutonVoirDescription);
        description.addOnLayoutChangeListener((vue, gauche, haut, droite, bas,
                                               ancienGauche, ancienHaut, ancienneDroite, ancienBas) -> {
            android.text.Layout disposition = description.getLayout();
            if (disposition == null) { bouton.setVisibility(View.GONE); return; }
            int derniereLigne = disposition.getLineCount() - 1;
            boolean tronquee = derniereLigne >= 3 && disposition.getEllipsisCount(derniereLigne) > 0;
            bouton.setVisibility(descriptionComplete || tronquee ? View.VISIBLE : View.GONE);
        });
    }

    private void demanderEnregistrementAudio() {
        if (publicationExistante) {
            afficherMessageAudio(R.string.audio_apres_publication);
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            permissionMicro.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        demarrerEnregistrementAudio();
    }

    private void demarrerEnregistrementAudio() {
        if (enregistrementAudio || observationId <= 0) return;
        java.io.File temporaire;
        try { temporaire = java.io.File.createTempFile("audio_", ".tmp", getFilesDir()); }
        catch (java.io.IOException erreur) { afficherMessageAudio(R.string.audio_erreur); return; }
        MediaRecorder enregistreur = new MediaRecorder();
        try {
            enregistreur.setAudioSource(MediaRecorder.AudioSource.MIC);
            enregistreur.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            enregistreur.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            enregistreur.setAudioEncodingBitRate(64_000);
            enregistreur.setAudioSamplingRate(44_100);
            enregistreur.setOutputFile(temporaire.getAbsolutePath());
            enregistreur.prepare();
            enregistreur.start();
        } catch (java.io.IOException | RuntimeException erreur) {
            enregistreur.release();
            temporaire.delete();
            afficherMessageAudio(R.string.audio_erreur);
            return;
        }
        enregistreurAudio = enregistreur;
        fichierAudioTemporaire = temporaire;
        enregistrementAudio = true;
        ((Button) findViewById(R.id.boutonEnregistrerAudio)).setText(R.string.arreter_enregistrement);
        findViewById(R.id.boutonEcouterAudioLocal).setEnabled(false);
        findViewById(R.id.boutonSupprimerAudio).setEnabled(false);
        afficherMessageAudio(R.string.enregistrement_audio);
        minuterieAudio.postDelayed(arretAutomatiqueAudio, 30_000);
    }

    private void arreterEnregistrementAudio(boolean arretAutomatique) {
        if (!enregistrementAudio) return;
        minuterieAudio.removeCallbacks(arretAutomatiqueAudio);
        boolean termine = true;
        try { enregistreurAudio.stop(); }
        catch (RuntimeException erreur) { termine = false; }
        finally {
            enregistreurAudio.release();
            enregistreurAudio = null;
        }
        enregistrementAudio = false;
        if (termine && fichierAudioTemporaire != null) {
            java.io.File destination = FichiersAudio.fichier(this, observationId);
            if (destination.exists() && !destination.delete()) termine = false;
            if (!termine || !fichierAudioTemporaire.renameTo(destination)) termine = false;
            if (termine) afficherMessageAudio(R.string.audio_enregistre);
        }
        if (fichierAudioTemporaire != null && fichierAudioTemporaire.exists()) fichierAudioTemporaire.delete();
        fichierAudioTemporaire = null;
        if (!termine) afficherMessageAudio(R.string.audio_trop_court);
        mettreAJourAudio();
    }

    private void ecouterAudioLocal() {
        java.io.File fichier = FichiersAudio.fichier(this, observationId);
        if (!fichier.isFile()) {
            afficherMessageAudio(R.string.audio_indisponible);
            return;
        }
        libererLecteurAudio();
        MediaPlayer lecteur = new MediaPlayer();
        try {
            lecteur.setDataSource(fichier.getAbsolutePath());
            lecteur.prepare();
            lecteur.start();
            lecteur.setOnCompletionListener(fin -> libererLecteurAudio());
            lecteurAudio = lecteur;
            afficherMessageAudio(R.string.audio_lecture);
        } catch (java.io.IOException | RuntimeException erreur) {
            lecteur.release();
            afficherMessageAudio(R.string.audio_indisponible);
        }
    }

    private void supprimerAudioLocal() {
        if (publicationExistante) {
            afficherMessageAudio(R.string.audio_apres_publication);
            return;
        }
        libererLecteurAudio();
        FichiersAudio.supprimer(this, observationId);
        afficherMessageAudio(R.string.audio_supprime);
        mettreAJourAudio();
    }

    private void mettreAJourAudio() {
        if (observationId <= 0) return;
        boolean existe = FichiersAudio.existe(this, observationId);
        Button enregistrer = findViewById(R.id.boutonEnregistrerAudio);
        Button ecouter = findViewById(R.id.boutonEcouterAudioLocal);
        Button supprimer = findViewById(R.id.boutonSupprimerAudio);
        enregistrer.setText(existe ? R.string.remplacer_audio : R.string.ajouter_audio);
        enregistrer.setVisibility(publicationExistante ? View.GONE : View.VISIBLE);
        enregistrer.setEnabled(true);
        ecouter.setVisibility(existe ? View.VISIBLE : View.GONE);
        ecouter.setEnabled(true);
        supprimer.setVisibility(existe && !publicationExistante ? View.VISIBLE : View.GONE);
        supprimer.setEnabled(true);
        if (publicationExistante && !existe) afficherMessageAudio(R.string.audio_apres_publication);
    }

    private void afficherMessageAudio(int texte) {
        TextView message = findViewById(R.id.messageAudioLocal);
        message.setText(texte);
    }

    private void libererLecteurAudio() {
        if (lecteurAudio != null) {
            lecteurAudio.release();
            lecteurAudio = null;
        }
    }

    @Override protected void onStop() {
        if (enregistrementAudio) arreterEnregistrementAudio(false);
        libererLecteurAudio();
        super.onStop();
    }

    private void afficherErreur(int texte) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            ((TextView) findViewById(R.id.messageDetail)).setText(texte);
        });
    }

    private void confirmerSuppression() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.supprimer_observation_titre)
                .setMessage(R.string.supprimer_observation_message)
                .setPositiveButton(R.string.supprimer, (dialogue, bouton) -> supprimerObservation())
                .setNegativeButton(R.string.annuler, null)
                .show();
    }

    private void supprimerObservation() {
        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        if (id <= 0) return;
        Button bouton = findViewById(R.id.boutonSupprimerObservation);
        TextView message = findViewById(R.id.messageSuppression);
        bouton.setEnabled(false);
        message.setText(R.string.suppression_en_cours);
        message.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String erreur = null;
            boolean supprimee = false;
            try (BaseObservations base = new BaseObservations(getApplicationContext())) {
                Observation observation = base.chercher(id);
                if (observation == null) {
                    erreur = getString(R.string.observation_introuvable);
                } else {
                    SessionUtilisateur session = SessionUtilisateur.lire(this);
                    boolean publiee = base.aPublication(id) || base.aBrouillon(id);
                    String identifiant = null;
                    if (publiee) {
                        if (session == null) {
                            erreur = getString(R.string.suppression_connexion_requise);
                        } else {
                            identifiant = base.identifiantPublication(id, session.getServeur(), session.getId());
                            if (identifiant == null) erreur = getString(R.string.suppression_autre_compte);
                        }
                    }
                    if (erreur == null) {
                        if (publiee) {
                            try {
                                new ServeurApi(session.getServeur()).supprimerObservation(identifiant, session);
                            } catch (ErreurApi exception) {
                                // 404 : la publication a déjà disparu en ligne, on peut nettoyer le local.
                                if (exception.getStatut() != 404) erreur = exception.getMessage();
                            }
                        }
                        if (erreur == null) {
                            base.supprimer(id);
                            supprimee = true;
                        }
                    }
                    if (supprimee) {
                        File photo = new File(getFilesDir(), observation.getNomPhoto());
                        if (photo.exists() && !photo.delete()) {
                            android.util.Log.w("DetailObservation", "Photo locale non supprimée");
                        }
                        FichiersAudio.supprimer(this, id);
                    }
                }
            } catch (Exception exception) {
                erreur = getString(R.string.suppression_erreur);
            }
            String messageErreur = erreur;
            boolean terminee = supprimee;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (messageErreur != null) {
                    message.setText(messageErreur);
                    message.setVisibility(View.VISIBLE);
                    bouton.setEnabled(true);
                    return;
                }
                if (terminee) {
                    Toast.makeText(this, R.string.observation_supprimee, Toast.LENGTH_SHORT).show();
                    finish();
                }
            });
        }).start();
    }
}
