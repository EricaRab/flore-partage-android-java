package fr.umontpellier.florepartage;

import android.content.Context;
import android.database.sqlite.SQLiteException;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;

/** Lecture réseau et copie locale, indépendantes de l'activité qui peut être recréée. */
public class BotaniqueViewModel extends ViewModel {
    public static final class Etat {
        public final boolean enCours, copieLocale, choixTermine;
        public final String nom, message;
        public final FicheBotanique fiche;
        Etat(boolean enCours, boolean copieLocale, String nom, String message, FicheBotanique fiche) {
            this(enCours, copieLocale, nom, message, fiche, false);
        }
        Etat(boolean enCours, boolean copieLocale, String nom, String message, FicheBotanique fiche, boolean choixTermine) {
            this.enCours = enCours; this.copieLocale = copieLocale; this.nom = nom; this.message = message; this.fiche = fiche;
            this.choixTermine = choixTermine;
        }
    }
    private final MutableLiveData<Etat> etat = new MutableLiveData<>(new Etat(false, false, "", "", null));
    private final Handler interfacePrincipale = new Handler(Looper.getMainLooper());
    private boolean initialise;
    private int generation;
    public LiveData<Etat> getEtat() { return etat; }

    public void initialiser(Context contexte, String nom) {
        if (initialise) return;
        initialise = true;
        charger(contexte, nom, false);
    }
    public void rechercher(Context contexte, String nom) { charger(contexte, nom, true); }

    public void choisir(Context contexte, long idLocal, String idPublic, boolean retirer) {
        Etat avant = etat.getValue();
        if (avant.enCours || (!retirer && (avant.fiche == null || !avant.fiche.peutAssocier()))) return;
        Context application = contexte.getApplicationContext();
        int numero = ++generation;
        etat.setValue(new Etat(true, avant.copieLocale, avant.nom, application.getString(R.string.enregistrement_espece_en_cours), avant.fiche));
        new Thread(() -> {
            boolean succes = false;
            String message = "";
            SessionUtilisateur session = null;
            try {
                if (idPublic != null) {
                    session = SessionUtilisateur.lire(application);
                    if (session == null) throw new ErreurApi(401, application.getString(R.string.connexion_necessaire_publication));
                    ServeurApi api = new ServeurApi(session.getServeur());
                    if (retirer) api.retirerEspece(idPublic, session);
                    else api.associerEspece(idPublic, avant.fiche.identifiantAccepte, session);
                    if (!session.getServeur().equals(ConfigurationServeur.lireAdresse(application)))
                        throw new IOException(application.getString(R.string.serveur_modifie_publication));
                } else {
                    try (BaseObservations base = new BaseObservations(application)) {
                        base.enregistrerEspece(idLocal, retirer ? null : EspeceDeclaree.depuisFiche(avant.fiche));
                    }
                }
                succes = true;
            } catch (ErreurApi erreur) {
                if (erreur.getStatut() == 401 && session != null
                        && session.getServeur().equals(ConfigurationServeur.lireAdresse(application))) SessionUtilisateur.effacer(application);
                message = erreur.getStatut() == 404 ? application.getString(R.string.serveur_especes_indisponible) : erreur.getMessage();
            } catch (JSONException | IllegalArgumentException erreur) { message = application.getString(R.string.erreur_donnees_espece); }
            catch (IOException | SecurityException | SQLiteException erreur) { message = application.getString(R.string.erreur_enregistrement_espece); }
            Etat resultat = new Etat(false, avant.copieLocale, avant.nom, message, avant.fiche, succes);
            interfacePrincipale.post(() -> { if (numero == generation) etat.setValue(resultat); });
        }).start();
    }

    private void charger(Context contexte, String saisie, boolean reseau) {
        if (etat.getValue().enCours) return;
        String nom = saisie == null ? "" : saisie.trim();
        Context application = contexte.getApplicationContext();
        if (nom.length() < 2 || nom.length() > 100 || contientControle(nom)) {
            etat.setValue(new Etat(false, false, nom, application.getString(R.string.erreur_nom_botanique), null));
            return;
        }
        Etat avant = etat.getValue();
        FicheBotanique precedente = nom.equalsIgnoreCase(avant.nom) ? avant.fiche : null;
        int numero = ++generation;
        etat.setValue(new Etat(true, avant.copieLocale && precedente != null, nom,
                application.getString(reseau ? R.string.consultation_gbif_en_cours : R.string.lecture_copie_botanique), precedente));
        new Thread(() -> {
            FicheBotanique fiche = precedente;
            boolean locale = avant.copieLocale && precedente != null;
            String message = "";
            try {
                if (reseau) {
                    String adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(application));
                    JSONObject reponse = new ServeurApi(adresse).chercherBotanique(nom);
                    fiche = FicheBotanique.depuisJson(reponse);
                    if (!nom.equals(fiche.nomRecherche)) throw new JSONException("Nom inattendu");
                    locale = false;
                    try (BaseObservations base = new BaseObservations(application)) { base.enregistrerFicheBotanique(nom, reponse.toString()); }
                    catch (SQLiteException erreur) { message = application.getString(R.string.erreur_copie_botanique); }
                } else {
                    try (BaseObservations base = new BaseObservations(application)) {
                        String copie = base.lireFicheBotanique(nom);
                        if (copie != null) {
                            fiche = FicheBotanique.depuisJson(new JSONObject(copie));
                            if (!nom.equalsIgnoreCase(fiche.nomRecherche)) throw new JSONException("Copie d'un autre nom");
                            locale = true;
                        }
                    }
                }
            } catch (ErreurApi erreur) { message = erreur.getStatut() == 404 ? application.getString(R.string.serveur_botanique_indisponible) : erreur.getMessage(); }
            catch (JSONException erreur) {
                fiche = precedente; locale = avant.copieLocale && precedente != null;
                message = application.getString(reseau ? R.string.erreur_reponse_serveur : R.string.erreur_lecture_copie_botanique);
            }
            catch (IllegalArgumentException erreur) { message = application.getString(R.string.configurer_serveur_compte); }
            catch (SQLiteException erreur) { message = application.getString(R.string.erreur_lecture_copie_botanique); }
            catch (IOException | SecurityException erreur) { message = application.getString(R.string.erreur_connexion_botanique); }
            Etat resultat = new Etat(false, locale, nom, message, fiche);
            interfacePrincipale.post(() -> { if (numero == generation) etat.setValue(resultat); });
        }).start();
    }
    private boolean contientControle(String texte) {
        for (int i = 0; i < texte.length(); i++) if (Character.isISOControl(texte.charAt(i))) return true;
        return false;
    }
    @Override protected void onCleared() { generation++; }
}
