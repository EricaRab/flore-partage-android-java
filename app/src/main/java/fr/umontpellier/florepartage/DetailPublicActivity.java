package fr.umontpellier.florepartage;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Consultation publique : le jeton, quand il existe, sert aux likes liés au compte. */
public class DetailPublicActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "identifiant_publication";
    private static final String[] MOTIFS = {"contenu_choquant", "spam", "mauvaise_identification", "autre"};
    private static final String PAQUET_GOOGLE_MAPS = "com.google.android.apps.maps";
    private int numeroChargement, numeroInteractions;
    private boolean chargement, rechargerApres, detailCharge, chargementInteractions, chargementAime, envoiCommentaire;
    private boolean publicationEnCours, suiviEnCours, suiviAuteur;
    private String identifiantPublic, adressePublique, pseudoAuteur;
    private long nombreLikes;
    private ObservationPublique observationAffichee;
    private LocalisationTelephone localisation;
    private MediaPlayer lecteurAudioPublic;
    private boolean chargementAudioPublic;
    private SessionUtilisateur sessionPublique;
    private boolean aimeServeur;
    private boolean descriptionComplete;
    private final ActivityResultLauncher<Intent> choixEspece = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), resultat -> {
        if (resultat.getResultCode() == RESULT_OK) { if (chargement) rechargerApres = true; else charger(); }
    });
    private final ActivityResultLauncher<String[]> demandePosition = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), resultats -> {
                if (resultats.containsValue(true)) chercherPositionPourItineraire();
                else afficherMessageItineraire(R.string.position_refusee);
            });

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        setContentView(R.layout.activity_detail_observation);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranDetail), (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
        findViewById(R.id.boutonRetourDetail).setOnClickListener(vue -> finish());
        findViewById(R.id.boutonRechargerPublic).setVisibility(View.VISIBLE);
        findViewById(R.id.boutonRechargerPublic).setOnClickListener(vue -> charger());
        findViewById(R.id.boutonAimer).setOnClickListener(vue -> basculerAime());
        findViewById(R.id.boutonSignaler).setOnClickListener(vue -> choisirMotifSignalement());
        findViewById(R.id.boutonOptionsDetail).setVisibility(View.VISIBLE);
        findViewById(R.id.boutonOptionsDetail).setOnClickListener(this::afficherOptionsDetail);
        findViewById(R.id.boutonVoirDescription).setOnClickListener(vue -> basculerDescription());
        installerBoutonDescription();
        findViewById(R.id.boutonEnvoyerCommentaire).setOnClickListener(vue -> envoyerCommentaire());
        findViewById(R.id.commentaireConnexionRequise).setOnClickListener(vue ->
                startActivity(new Intent(this, CompteActivity.class)));
        afficherFormulaireCommentaire();
        charger();
    }

    private void charger() {
        if (chargement) return;
        String id = getIntent().getStringExtra(EXTRA_ID);
        String adresse;
        try {
            if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException();
            adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this));
        } catch (IllegalArgumentException | NullPointerException erreur) {
            ((TextView) findViewById(R.id.messageDetail)).setText(R.string.erreur_reponse_serveur);
            return;
        }
        identifiantPublic = id;
        adressePublique = adresse;
        sessionPublique = SessionUtilisateur.lire(this);
        chargement = true;
        int numero = ++numeroChargement;
        findViewById(R.id.boutonRechargerPublic).setEnabled(false);
        ((TextView) findViewById(R.id.messageDetail)).setText(R.string.chargement_observations);
        findViewById(R.id.messageDetail).setVisibility(View.VISIBLE);
        new Thread(() -> {
            ObservationPublique observation = null;
            Bitmap image = null;
            ProfilPublic profil = null;
            String erreur = null;
            try {
                ServeurApi api = new ServeurApi(adresse);
                observation = api.lireObservation(id, sessionPublique);
                if (sessionPublique != null && !sessionPublique.getId().equals(observation.getAuteurId())
                        && !observation.estBrouillon()) {
                    try { profil = api.lireProfil(observation.getAuteurId(), sessionPublique); }
                    catch (IOException | JSONException | IllegalArgumentException exception) {
                        // Le bouton de suivi reste masqué si le profil n'est pas accessible.
                    }
                }
                try { image = FichiersPhotos.decoderPhotoPublique(api.lirePhoto(id, false, sessionPublique), false); }
                catch (IOException | JSONException exception) { /* Le texte reste consultable si l'image manque. */ }
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (JSONException exception) { erreur = getString(R.string.erreur_reponse_serveur); }
            catch (IOException | SecurityException exception) { erreur = getString(R.string.erreur_connexion_serveur); }
            ObservationPublique resultat = observation;
            Bitmap photo = image;
            ProfilPublic profilAuteur = profil;
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || numero != numeroChargement) return;
                chargement = false;
                if (rechargerApres) { rechargerApres = false; charger(); return; }
                findViewById(R.id.boutonRechargerPublic).setEnabled(true);
                if (message != null) {
                    detailCharge = false;
                    observationAffichee = null;
                    findViewById(R.id.boutonItineraire).setVisibility(View.GONE);
                    findViewById(R.id.boutonGoogleMaps).setVisibility(View.GONE);
                    findViewById(R.id.messageItineraire).setVisibility(View.GONE);
                    findViewById(R.id.sectionAudioPublique).setVisibility(View.GONE);
                    findViewById(R.id.sectionInteractions).setVisibility(View.GONE);
                    findViewById(R.id.barreActionsDetail).setVisibility(View.GONE);
                    findViewById(R.id.boutonPublierBrouillon).setVisibility(View.GONE);
                    findViewById(R.id.boutonSuivreAuteur).setVisibility(View.GONE);
                    findViewById(R.id.boutonSupprimerObservation).setVisibility(View.GONE);
                    ((TextView) findViewById(R.id.messagePublierBrouillon)).setText("");
                    ((TextView) findViewById(R.id.messageDetail)).setText(message);
                    return;
                }
                detailCharge = true;
                observationAffichee = resultat;
                findViewById(R.id.sectionAudioPublique).setVisibility(resultat.aAudio() ? View.VISIBLE : View.GONE);
                if (resultat.aAudio()) {
                    findViewById(R.id.boutonEcouterAudioPublic).setOnClickListener(v -> ecouterAudioPublic(resultat.getId()));
                    ((TextView) findViewById(R.id.messageAudioPublic)).setText("");
                }
                findViewById(R.id.boutonItineraire).setVisibility(View.VISIBLE);
                findViewById(R.id.boutonItineraire).setOnClickListener(v -> choisirItineraire());
                findViewById(R.id.boutonGoogleMaps).setVisibility(View.VISIBLE);
                findViewById(R.id.boutonGoogleMaps).setOnClickListener(v -> ouvrirItineraireGoogleMaps());
                findViewById(R.id.messageItineraire).setVisibility(View.GONE);
                AffichageObservation.afficher(this, resultat.getInformations(), photo);
                descriptionComplete = false;
                TextView description = findViewById(R.id.detailDescription);
                description.setMaxLines(4);
                description.setEllipsize(TextUtils.TruncateAt.END);
                TextView voirDescription = findViewById(R.id.boutonVoirDescription);
                voirDescription.setText(R.string.voir_plus);
                voirDescription.setVisibility(View.GONE);
                description.requestLayout();
                EspeceDeclaree espece = resultat.getEspece();
                AffichageObservation.afficherEspece(this, espece, true);
                findViewById(R.id.boutonBotanique).setVisibility(View.VISIBLE);
                findViewById(R.id.boutonBotanique).setOnClickListener(v -> {
                    Intent intention = new Intent(this, BotaniqueActivity.class).putExtra(BotaniqueActivity.EXTRA_NOM,
                            espece == null ? resultat.getInformations().getNomPlante() : espece.nomScientifique);
                    SessionUtilisateur session = SessionUtilisateur.lire(this);
                    if (session != null && session.getId().equals(resultat.getAuteurId())) intention
                            .putExtra(BotaniqueActivity.EXTRA_PUBLIC, resultat.getId()).putExtra(BotaniqueActivity.EXTRA_RETIRER, espece != null);
                    choixEspece.launch(intention);
                });
                findViewById(R.id.boutonMemeEspece).setVisibility(espece == null ? View.GONE : View.VISIBLE);
                findViewById(R.id.boutonMemeGenre).setVisibility(espece == null || espece.identifiantGenre == null ? View.GONE : View.VISIBLE);
                if (espece != null) {
                    findViewById(R.id.boutonMemeEspece).setOnClickListener(v -> ouvrirRecherche(new CriteresRecherche("", null, null, null, null, null, null, espece.identifiant, null)));
                    findViewById(R.id.boutonMemeGenre).setOnClickListener(v -> ouvrirRecherche(new CriteresRecherche("", null, null, null, null, null, null, null, espece.identifiantGenre)));
                }
                TextView auteur = findViewById(R.id.detailAuteur);
                auteur.setVisibility(View.VISIBLE);
                auteur.setText(getString(R.string.auteur_observation, resultat.getAuteurPseudo()));
                pseudoAuteur = resultat.getAuteurPseudo();
                Button boutonSuivre = findViewById(R.id.boutonSuivreAuteur);
                if (profilAuteur != null) {
                    suiviAuteur = profilAuteur.estSuivi();
                    boutonSuivre.setVisibility(View.VISIBLE);
                    boutonSuivre.setOnClickListener(v -> basculerSuivi());
                    afficherSuivi();
                } else {
                    suiviAuteur = false;
                    boutonSuivre.setVisibility(View.GONE);
                }
                GroupeResume groupe = resultat.getGroupe();
                TextView groupeVue = findViewById(R.id.detailGroupe);
                groupeVue.setVisibility(groupe == null ? View.GONE : View.VISIBLE);
                if (groupe != null) groupeVue.setText(getString(R.string.groupe_publication_titre, groupe.nom));
                boolean brouillon = resultat.estBrouillon();
                int visibilitePublique = brouillon ? View.GONE : View.VISIBLE;
                findViewById(R.id.boutonAuteurPublic).setVisibility(visibilitePublique);
                findViewById(R.id.boutonAuteurPublic).setOnClickListener(v -> ouvrirRecherche(new CriteresRecherche(
                        "", resultat.getAuteurId(), null, null, null, null, null)));
                findViewById(R.id.boutonAutourPublic).setVisibility(visibilitePublique);
                findViewById(R.id.boutonAutourPublic).setOnClickListener(v -> ouvrirRecherche(new CriteresRecherche(
                        "", null, null, null, resultat.getInformations().getLatitude(), resultat.getInformations().getLongitude(), 5.0)));
                findViewById(R.id.boutonSimilaires).setVisibility(visibilitePublique);
                findViewById(R.id.boutonSimilaires).setOnClickListener(v -> startActivity(
                        new Intent(this, SimilairesActivity.class).putExtra(SimilairesActivity.EXTRA_ID, id)));
                DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE);
                ((TextView) findViewById(R.id.detailEnregistreeLe)).setText(brouillon
                        ? getString(R.string.brouillon_non_publie)
                        : getString(R.string.publiee_le, format.format(new Date(resultat.getPublieeLe()))));
                boolean estAuteur = sessionPublique != null && sessionPublique.getId().equals(resultat.getAuteurId());
                Button boutonPublier = findViewById(R.id.boutonPublierBrouillon);
                boutonPublier.setVisibility(brouillon && estAuteur ? View.VISIBLE : View.GONE);
                ((TextView) findViewById(R.id.messagePublierBrouillon)).setText("");
                if (brouillon && estAuteur) boutonPublier.setOnClickListener(v -> publierBrouillon(resultat));
                Button boutonSupprimer = findViewById(R.id.boutonSupprimerObservation);
                boutonSupprimer.setVisibility(estAuteur ? View.VISIBLE : View.GONE);
                boutonSupprimer.setEnabled(true);
                ((TextView) findViewById(R.id.messageSuppression)).setText("");
                if (estAuteur) boutonSupprimer.setOnClickListener(v -> confirmerSuppression(resultat));
                findViewById(R.id.sectionInteractions).setVisibility(brouillon ? View.GONE : View.VISIBLE);
                findViewById(R.id.sectionExplorer).setVisibility(brouillon ? View.GONE : View.VISIBLE);
                findViewById(R.id.barreActionsDetail).setVisibility(brouillon ? View.GONE : View.VISIBLE);
                if (!brouillon) {
                    afficherFormulaireCommentaire();
                    chargerInteractions(id, adresse, false);
                }
            });
        }).start();
    }

    /** Affiche « Suivre » ou « Ne plus suivre » selon l'état connu. */
    private void afficherSuivi() {
        Button bouton = findViewById(R.id.boutonSuivreAuteur);
        bouton.setText(suiviAuteur ? R.string.suivi : R.string.suivre);
        bouton.setEnabled(!suiviEnCours);
    }

    private void basculerSuivi() {
        if (sessionPublique == null || observationAffichee == null || suiviEnCours) return;
        suiviEnCours = true;
        boolean suivre = !suiviAuteur;
        String auteur = observationAffichee.getAuteurId();
        afficherSuivi();
        new Thread(() -> {
            ProfilPublic profil = null;
            String erreur = null;
            try {
                ServeurApi api = new ServeurApi(adressePublique);
                profil = suivre ? api.suivre(auteur, sessionPublique)
                        : api.nePlusSuivre(auteur, sessionPublique);
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.erreur_suivi);
            }
            ProfilPublic resultat = profil;
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                suiviEnCours = false;
                if (resultat == null) {
                    afficherSuivi();
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    return;
                }
                suiviAuteur = resultat.estSuivi();
                afficherSuivi();
                Toast.makeText(this, getString(suiviAuteur ? R.string.suivi_actif : R.string.suivi_arrete,
                        pseudoAuteur), Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    /** Publie un brouillon stocké sur le serveur, sans renvoyer la photo. */
    private void publierBrouillon(ObservationPublique observation) {
        if (sessionPublique == null || publicationEnCours) return;
        publicationEnCours = true;
        Button bouton = findViewById(R.id.boutonPublierBrouillon);
        TextView message = findViewById(R.id.messagePublierBrouillon);
        bouton.setEnabled(false);
        message.setText(R.string.publication_en_cours);
        new Thread(() -> {
            String erreur = null;
            try {
                new ServeurApi(adressePublique).publierBrouillon(observation.getId(), null, sessionPublique);
            } catch (ErreurApi exception) { erreur = messageErreur(exception); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.erreur_publication_serveur);
            }
            String resultat = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                publicationEnCours = false;
                bouton.setEnabled(true);
                if (resultat != null) { message.setText(resultat); return; }
                charger();
            });
        }).start();
    }

    private void chargerInteractions(String id, String adresse, boolean messageAjout) {
        if (chargementInteractions) return;
        chargementInteractions = true;
        int numero = ++numeroInteractions;
        TextView message = findViewById(R.id.messageCommentaires);
        message.setText(R.string.chargement_commentaires);
        message.setVisibility(View.VISIBLE);
        new Thread(() -> {
            long likes = -1;
            boolean aime = false;
            String erreurLikes = null, erreurCommentaires = null;
            List<CommentairePublic> commentaires = null;
            ServeurApi api = new ServeurApi(adresse);
            try {
                JSONObject reponseLikes = api.lireLikes(id, sessionPublique);
                likes = reponseLikes.getLong("nombre");
                aime = reponseLikes.optBoolean("aime", false);
                if (likes < 0) throw new JSONException("Nombre de likes invalide");
            } catch (ErreurApi exception) { erreurLikes = messageErreur(exception); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreurLikes = getString(R.string.likes_indisponibles); }
            try {
                JSONArray tableau = api.lireCommentaires(id, sessionPublique);
                commentaires = new ArrayList<>();
                for (int i = 0; i < tableau.length(); i++) commentaires.add(CommentairePublic.depuisJson(tableau.getJSONObject(i)));
            } catch (ErreurApi exception) { erreurCommentaires = messageErreur(exception); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreurCommentaires = getString(R.string.erreur_commentaires); }
            long nombre = likes;
            boolean aimeCompte = aime;
            List<CommentairePublic> liste = commentaires;
            String erreurLike = erreurLikes, erreurCommentaire = erreurCommentaires;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || numero != numeroInteractions) return;
                chargementInteractions = false;
                if (nombre >= 0) {
                    nombreLikes = nombre;
                    aimeServeur = aimeCompte;
                    afficherLikes();
                } else {
                    ((TextView) findViewById(R.id.detailLikes)).setText(erreurLike);
                }
                afficherCommentaires(liste, erreurCommentaire, messageAjout);
            });
        }).start();
    }

    private void afficherLikes() {
        if (identifiantPublic == null) return;
        ((TextView) findViewById(R.id.detailLikes)).setText(getString(R.string.likes_detail, nombreLikes));
        Button bouton = findViewById(R.id.boutonAimer);
        bouton.setText(String.valueOf(nombreLikes));
        Drawable coeur = ContextCompat.getDrawable(this,
                aimeAffiche() ? R.drawable.ic_moderne_coeur_plein : R.drawable.ic_moderne_coeur);
        if (coeur != null) {
            coeur = coeur.mutate();
            DrawableCompat.setTint(coeur, ContextCompat.getColor(this, R.color.rouge));
            bouton.setCompoundDrawablesRelativeWithIntrinsicBounds(coeur, null, null, null);
        }
        bouton.setContentDescription(getString(aimeAffiche() ? R.string.retirer_aime : R.string.aimer));
    }

    /** Avec un compte, l'état vient du serveur ; sans compte, du souvenir local de l'appareil. */
    private boolean aimeAffiche() {
        return sessionPublique != null ? aimeServeur : AppareilLocal.aime(this, identifiantPublic);
    }

    private void basculerAime() {
        if (identifiantPublic == null || chargementAime) return;
        boolean aime = aimeAffiche();
        String id = identifiantPublic, adresse = adressePublique;
        chargementAime = true;
        ((Button) findViewById(R.id.boutonAimer)).setEnabled(false);
        afficherMessageInteraction(R.string.interaction_en_cours);
        new Thread(() -> {
            JSONObject reponse = null;
            String erreur = null;
            try {
                ServeurApi api = new ServeurApi(adresse);
                reponse = aime ? api.retirerAime(id, AppareilLocal.identifiant(this), sessionPublique)
                        : api.aimer(id, AppareilLocal.identifiant(this), sessionPublique);
            } catch (ErreurApi exception) { erreur = messageErreur(exception); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.erreur_interaction); }
            JSONObject resultat = reponse;
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                chargementAime = false;
                findViewById(R.id.boutonAimer).setEnabled(true);
                if (message != null) { afficherMessageInteraction(message); return; }
                try {
                    long nombre = resultat == null ? -1 : resultat.getLong("nombre");
                    if (nombre < 0) throw new JSONException("Nombre invalide");
                    if (sessionPublique != null) aimeServeur = resultat.optBoolean("aime", !aime);
                    else AppareilLocal.definirAime(this, id, !aime);
                    nombreLikes = nombre;
                    afficherLikes();
                    findViewById(R.id.messageInteraction).setVisibility(View.GONE);
                } catch (JSONException exception) {
                    afficherMessageInteraction(getString(R.string.erreur_interaction));
                }
            });
        }).start();
    }

    private void choisirMotifSignalement() {
        String[] libelles = getResources().getStringArray(R.array.motifs_signalement);
        new AlertDialog.Builder(this)
                .setTitle(R.string.titre_signalement)
                .setSingleChoiceItems(libelles, -1, (dialogue, choix) -> {
                    dialogue.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.titre_signalement)
                            .setMessage(getString(R.string.confirmer_signalement, libelles[choix]))
                            .setPositiveButton(R.string.envoyer_signalement, (confirmation, bouton) -> envoyerSignalement(MOTIFS[choix]))
                            .setNegativeButton(R.string.annuler, null)
                            .show();
                })
                .setNegativeButton(R.string.annuler, null)
                .show();
    }

    private void envoyerSignalement(String motif) {
        if (identifiantPublic == null) return;
        String id = identifiantPublic, adresse = adressePublique;
        findViewById(R.id.boutonSignaler).setEnabled(false);
        afficherMessageInteraction(R.string.interaction_en_cours);
        new Thread(() -> {
            String erreur = null;
            try { new ServeurApi(adresse).signaler(id, AppareilLocal.identifiant(this), motif, sessionPublique); }
            catch (ErreurApi exception) { erreur = messageErreur(exception); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.erreur_signalement); }
            String message = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                findViewById(R.id.boutonSignaler).setEnabled(true);
                if (message != null) afficherMessageInteraction(message);
                else afficherMessageInteraction(R.string.signalement_envoye);
            });
        }).start();
    }

    private void envoyerCommentaire() {
        SessionUtilisateur session = SessionUtilisateur.lire(this);
        EditText champ = findViewById(R.id.champCommentaire);
        String texte = champ.getText().toString().trim();
        if (texte.isEmpty()) { champ.setError(getString(R.string.erreur_commentaire_vide)); return; }
        if (texte.length() > 500) { champ.setError(getString(R.string.erreur_commentaire_long)); return; }
        if (identifiantPublic == null || envoiCommentaire) return;
        String id = identifiantPublic, adresse = adressePublique;
        String appareil = AppareilLocal.identifiant(this);
        envoiCommentaire = true;
        champ.setError(null);
        afficherFormulaireCommentaire();
        afficherMessageCommentaires(R.string.interaction_en_cours);
        new Thread(() -> {
            String erreur = null;
            int statut = 0;
            try { new ServeurApi(adresse).ajouterCommentaire(id, texte, session, appareil); }
            catch (ErreurApi exception) { erreur = exception.getMessage(); statut = exception.getStatut(); }
            catch (IOException | JSONException | IllegalArgumentException exception) { erreur = getString(R.string.erreur_commentaire); }
            String message = erreur;
            int code = statut;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                envoiCommentaire = false;
                if (message != null) {
                    if (code == 401) {
                        SessionUtilisateur.effacer(this);
                        afficherFormulaireCommentaire();
                        afficherMessageCommentaires(R.string.session_expiree_commentaire);
                    } else {
                        afficherFormulaireCommentaire();
                        afficherMessageCommentaires(code == 404 ? getString(R.string.serveur_interactions_indisponible) : message);
                    }
                    return;
                }
                champ.setText("");
                afficherFormulaireCommentaire();
                chargerInteractions(id, adresse, true);
            });
        }).start();
    }

    private void afficherFormulaireCommentaire() {
        boolean connecte = SessionUtilisateur.lire(this) != null;
        findViewById(R.id.champCommentaire).setEnabled(!envoiCommentaire);
        findViewById(R.id.boutonEnvoyerCommentaire).setEnabled(!envoiCommentaire);
        TextView avis = findViewById(R.id.commentaireConnexionRequise);
        avis.setText(connecte ? "" : getString(R.string.commentaire_anonyme));
        avis.setVisibility(connecte ? View.GONE : View.VISIBLE);
    }

    private void afficherCommentaires(List<CommentairePublic> commentaires, String erreur, boolean messageAjout) {
        LinearLayout liste = findViewById(R.id.listeCommentaires);
        liste.removeAllViews();
        TextView message = findViewById(R.id.messageCommentaires);
        if (commentaires == null) {
            message.setText(erreur == null ? getString(R.string.erreur_commentaires) : erreur);
            message.setVisibility(View.VISIBLE);
            return;
        }
        if (commentaires.isEmpty()) {
            message.setText(R.string.aucun_commentaire);
            message.setVisibility(View.VISIBLE);
            return;
        }
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRANCE);
        for (CommentairePublic commentaire : commentaires) {
            TextView vue = new TextView(this);
            vue.setTextColor(getColor(R.color.texte_principal));
            vue.setTextSize(16);
            vue.setPadding(0, dp(8), 0, dp(8));
            vue.setText(getString(R.string.commentaire_affiche, commentaire.getAuteurPseudo(),
                    format.format(new Date(commentaire.getCreeLe())), commentaire.getTexte()));
            liste.addView(vue);
        }
        if (messageAjout) {
            message.setText(R.string.commentaire_ajoute);
            message.setVisibility(View.VISIBLE);
        } else {
            message.setVisibility(View.GONE);
        }
    }

    private void afficherMessageInteraction(int texte) { afficherMessageInteraction(getString(texte)); }
    private void afficherMessageInteraction(String texte) {
        TextView message = findViewById(R.id.messageInteraction);
        message.setText(texte);
        message.setVisibility(View.VISIBLE);
    }
    private void afficherMessageCommentaires(int texte) { afficherMessageCommentaires(getString(texte)); }
    private void afficherMessageCommentaires(String texte) {
        TextView message = findViewById(R.id.messageCommentaires);
        message.setText(texte);
        message.setVisibility(View.VISIBLE);
    }
    private String messageErreur(ErreurApi erreur) {
        return erreur.getStatut() == 404 ? getString(R.string.serveur_interactions_indisponible) : erreur.getMessage();
    }
    private int dp(int valeur) { return (int) (valeur * getResources().getDisplayMetrics().density); }

    private void ecouterAudioPublic(String id) {
        if (chargementAudioPublic) return;
        File cache = new File(getCacheDir(), "audio_" + id + ".m4a");
        if (cache.isFile()) { jouerAudioPublic(cache); return; }
        chargementAudioPublic = true;
        TextView message = findViewById(R.id.messageAudioPublic);
        message.setText(R.string.audio_telechargement);
        String adresse = adressePublique;
        new Thread(() -> {
            byte[] audio = null;
            String erreur = null;
            try { audio = new ServeurApi(adresse).lireAudio(id, sessionPublique); }
            catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.audio_indisponible);
            }
            byte[] contenu = audio;
            String messageErreur = erreur;
            if (contenu != null) {
                try (FileOutputStream sortie = new FileOutputStream(cache)) { sortie.write(contenu); }
                catch (IOException exception) { messageErreur = getString(R.string.audio_indisponible); }
            }
            String resultat = messageErreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                chargementAudioPublic = false;
                if (resultat != null) message.setText(resultat);
                else jouerAudioPublic(cache);
            });
        }).start();
    }

    private void jouerAudioPublic(File fichier) {
        libererLecteurAudioPublic();
        TextView message = findViewById(R.id.messageAudioPublic);
        MediaPlayer lecteur = new MediaPlayer();
        try {
            lecteur.setDataSource(fichier.getAbsolutePath());
            lecteur.prepare();
            lecteur.start();
            lecteur.setOnCompletionListener(fin -> {
                libererLecteurAudioPublic();
                message.setText("");
            });
            lecteurAudioPublic = lecteur;
            message.setText(R.string.audio_lecture);
        } catch (IOException | RuntimeException erreur) {
            lecteur.release();
            message.setText(R.string.audio_indisponible);
        }
    }

    private void libererLecteurAudioPublic() {
        if (lecteurAudioPublic != null) {
            lecteurAudioPublic.release();
            lecteurAudioPublic = null;
        }
    }

    private void demanderItineraire() {
        if (observationAffichee == null) return;
        boolean permission = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!permission) {
            afficherMessageItineraire(R.string.itineraire_permission);
            demandePosition.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
            return;
        }
        chercherPositionPourItineraire();
    }

    private void ouvrirItineraireGoogleMaps() {
        if (observationAffichee == null) return;
        Double latitude = observationAffichee.getInformations().getLatitude();
        Double longitude = observationAffichee.getInformations().getLongitude();
        if (latitude == null || longitude == null) {
            afficherMessageItineraire(R.string.itineraire_coordonnees_invalides);
            return;
        }
        // La destination est transmise en coordonnées, sans le nom de la plante.
        Uri destination = Uri.parse("https://www.google.com/maps/dir/?api=1&destination="
                + latitude + "," + longitude + "&travelmode=driving&dir_action=navigate");
        Intent intention = new Intent(Intent.ACTION_VIEW, destination);
        intention.setPackage(PAQUET_GOOGLE_MAPS);
        try {
            startActivity(intention);
            return;
        } catch (ActivityNotFoundException exception) {
            // Google Maps absent : proposer l'URL aux applications disponibles.
        }
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW, destination),
                    getString(R.string.ouvrir_carte_titre)));
        } catch (ActivityNotFoundException exception) {
            afficherMessageItineraire(R.string.application_carte_absente);
        }
    }

    private void chercherPositionPourItineraire() {
        if (observationAffichee == null) return;
        if (localisation == null) localisation = new LocalisationTelephone(this);
        afficherMessageItineraire(R.string.recherche_position);
        localisation.chercher(new LocalisationTelephone.Reception() {
            @Override public void surPosition(Location position) { ouvrirItineraire(position); }
            @Override public void surErreur(int message) { afficherMessageItineraire(message); }
        });
    }

    private void ouvrirItineraire(Location position) {
        if (observationAffichee == null) return;
        Double arriveeLatitude = observationAffichee.getInformations().getLatitude();
        Double arriveeLongitude = observationAffichee.getInformations().getLongitude();
        if (arriveeLatitude == null || arriveeLongitude == null) {
            afficherMessageItineraire(R.string.itineraire_coordonnees_invalides);
            return;
        }
        findViewById(R.id.messageItineraire).setVisibility(View.GONE);
        startActivity(new Intent(this, ItineraireActivity.class)
                .putExtra(ItineraireActivity.EXTRA_DEPART_LATITUDE, position.getLatitude())
                .putExtra(ItineraireActivity.EXTRA_DEPART_LONGITUDE, position.getLongitude())
                .putExtra(ItineraireActivity.EXTRA_ARRIVEE_LATITUDE, arriveeLatitude.doubleValue())
                .putExtra(ItineraireActivity.EXTRA_ARRIVEE_LONGITUDE, arriveeLongitude.doubleValue())
                .putExtra(ItineraireActivity.EXTRA_NOM, observationAffichee.getInformations().getNomPlante()));
    }

    private void afficherMessageItineraire(int texte) { afficherMessageItineraire(getString(texte)); }
    /** Menu du ⋮ : partage et signalement. */
    private void afficherOptionsDetail(View ancre) {
        if (observationAffichee == null) return;
        PopupMenu menu = new PopupMenu(this, ancre);
        menu.getMenu().add(0, 1, 0, R.string.partager_observation);
        menu.getMenu().add(0, 2, 1, R.string.titre_signalement);
        menu.setOnMenuItemClickListener(element -> {
            if (element.getItemId() == 1) { partagerObservation(); return true; }
            if (element.getItemId() == 2) { findViewById(R.id.boutonSignaler).performClick(); return true; }
            return false;
        });
        menu.show();
    }

    /** Laisse choisir entre le tracé OSRM et Google Maps. */
    private void choisirItineraire() {
        if (observationAffichee == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.itineraire_choix_titre)
                .setItems(new CharSequence[]{getString(R.string.itineraire_trace_carte),
                        getString(R.string.itineraire_google_maps)}, (dialogue, choix) -> {
                    if (choix == 0) demanderItineraire();
                    else ouvrirItineraireGoogleMaps();
                })
                .show();
    }

    private void partagerObservation() {
        if (observationAffichee == null) return;
        String texte = getString(R.string.partage_observation,
                observationAffichee.getInformations().getNomPlante(),
                observationAffichee.getInformations().getLieu());
        Intent partage = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, texte);
        startActivity(Intent.createChooser(partage, getString(R.string.partager_observation)));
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

    /** Affiche « Voir plus » uniquement si le texte est réellement coupé, après la mise en page. */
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

    private void afficherMessageItineraire(String texte) {
        TextView message = findViewById(R.id.messageItineraire);
        message.setText(texte);
        message.setVisibility(View.VISIBLE);
    }

    private void ouvrirRecherche(CriteresRecherche criteres) {
        startActivity(criteres.ecrireDans(new Intent(this, FilPublicActivity.class)));
    }

    /** Suppression définitive réservée à l'auteur (brouillon ou publication). */
    private void confirmerSuppression(ObservationPublique observation) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.supprimer_observation_titre)
                .setMessage(R.string.supprimer_observation_message)
                .setPositiveButton(R.string.supprimer, (dialogue, bouton) -> supprimerObservation(observation))
                .setNegativeButton(R.string.annuler, null)
                .show();
    }

    private void supprimerObservation(ObservationPublique observation) {
        if (sessionPublique == null) return;
        Button bouton = findViewById(R.id.boutonSupprimerObservation);
        TextView message = findViewById(R.id.messageSuppression);
        bouton.setEnabled(false);
        message.setText(R.string.suppression_en_cours);
        message.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String erreur = null;
            try {
                new ServeurApi(adressePublique).supprimerObservation(observation.getId(), sessionPublique);
            } catch (ErreurApi exception) {
                erreur = exception.getMessage();
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                erreur = getString(R.string.suppression_erreur);
            }
            String resultat = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (resultat != null) {
                    message.setText(resultat);
                    message.setVisibility(View.VISIBLE);
                    bouton.setEnabled(true);
                    return;
                }
                try (BaseObservations base = new BaseObservations(getApplicationContext())) {
                    base.supprimerParPublication(sessionPublique.getId(), observation.getId());
                } catch (RuntimeException ignore) {
                    // La copie locale sera nettoyée à la prochaine occasion.
                }
                Toast.makeText(this, R.string.observation_supprimee, Toast.LENGTH_SHORT).show();
                finish();
            });
        }).start();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!detailCharge) return;
        afficherFormulaireCommentaire();
        if (!chargementInteractions) chargerInteractions(identifiantPublic, adressePublique, false);
    }

    @Override protected void onDestroy() {
        numeroInteractions++;
        if (localisation != null) localisation.annuler();
        libererLecteurAudioPublic();
        super.onDestroy();
    }
}
