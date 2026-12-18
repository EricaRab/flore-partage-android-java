package fr.umontpellier.florepartage;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import org.json.JSONException;

import java.io.IOException;

/** Garde une opération de compte pendant la rotation, sans retenir l'activité ni ses champs. */
public class CompteViewModel extends ViewModel {
    public static class Etat {
        public final boolean chargement;
        public final SessionUtilisateur session;
        public final String message;

        Etat(boolean chargement, SessionUtilisateur session, String message) {
            this.chargement = chargement;
            this.session = session;
            this.message = message;
        }
    }

    private interface Action {
        SessionUtilisateur executer(ServeurApi api) throws IOException, JSONException;
    }

    private final MutableLiveData<Etat> etat = new MutableLiveData<>(new Etat(false, null, ""));
    private boolean initialise;

    public LiveData<Etat> getEtat() { return etat; }

    public boolean initialiser(Context contexte) {
        if (initialise) return false;
        initialise = true;
        SessionUtilisateur session = SessionUtilisateur.lire(contexte);
        etat.setValue(new Etat(false, session, contexte.getString(session == null
                ? R.string.compte_non_connecte : R.string.session_memorisee)));
        return true;
    }

    public void inscrire(Context contexte, String pseudo, String courriel, String motDePasse) {
        executer(contexte, api -> api.inscrire(pseudo, courriel, motDePasse), false);
    }

    public void connecter(Context contexte, String courriel, String motDePasse) {
        executer(contexte, api -> api.connecter(courriel, motDePasse), false);
    }

    public void verifier(Context contexte) {
        SessionUtilisateur session = SessionUtilisateur.lire(contexte);
        if (session == null) {
            etat.setValue(new Etat(false, null, contexte.getString(R.string.compte_non_connecte)));
            return;
        }
        executer(contexte, api -> api.verifierSession(session), true);
    }

    private void executer(Context contexte, Action action, boolean verification) {
        if (etat.getValue().chargement) return;
        Context application = contexte.getApplicationContext();
        String adresse;
        try {
            adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(application));
        } catch (IllegalArgumentException erreur) {
            etat.setValue(new Etat(false, SessionUtilisateur.lire(application), application.getString(R.string.configurer_serveur_compte)));
            return;
        }
        etat.setValue(new Etat(true, SessionUtilisateur.lire(application), application.getString(R.string.operation_compte_en_cours)));
        new Thread(() -> {
            String message;
            try {
                SessionUtilisateur resultat = action.executer(new ServeurApi(adresse));
                if (!adresse.equals(ConfigurationServeur.lireAdresse(application))) {
                    message = application.getString(R.string.serveur_modifie_compte);
                } else {
                    resultat.enregistrer(application);
                    message = application.getString(R.string.compte_connecte);
                }
            } catch (ErreurApi erreur) {
                if (verification && erreur.getStatut() == 401
                        && adresse.equals(ConfigurationServeur.lireAdresse(application))) {
                    SessionUtilisateur.effacer(application);
                }
                message = erreur.getMessage();
            } catch (JSONException erreur) {
                message = application.getString(R.string.erreur_reponse_serveur);
            } catch (IOException | SecurityException erreur) {
                message = application.getString(verification
                        ? R.string.session_non_verifiee : R.string.erreur_connexion_serveur);
            }
            etat.postValue(new Etat(false, SessionUtilisateur.lire(application), message));
        }).start();
    }

    public void deconnecter(Context contexte) {
        if (etat.getValue().chargement) return;
        Context application = contexte.getApplicationContext();
        SessionUtilisateur session = SessionUtilisateur.lire(application);
        SessionUtilisateur.effacer(application);
        if (session == null) {
            etat.setValue(new Etat(false, null, application.getString(R.string.compte_deconnecte)));
            return;
        }
        etat.setValue(new Etat(true, session, application.getString(R.string.operation_compte_en_cours)));
        new Thread(() -> {
            String message = application.getString(R.string.compte_deconnecte);
            try {
                new ServeurApi(session.getServeur()).deconnecter(session);
            } catch (ErreurApi erreur) {
                if (erreur.getStatut() != 401) message = application.getString(R.string.deconnexion_locale);
            } catch (IOException | JSONException | SecurityException erreur) {
                message = application.getString(R.string.deconnexion_locale);
            }
            etat.postValue(new Etat(false, SessionUtilisateur.lire(application), message));
        }).start();
    }
}
