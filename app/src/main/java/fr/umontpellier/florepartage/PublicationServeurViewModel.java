package fr.umontpellier.florepartage;

import android.content.Context;
import android.database.sqlite.SQLiteException;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import org.json.JSONException;
import java.io.IOException;

/** L'envoi continue pendant une rotation. Son UUID est enregistré avant la première requête. */
public class PublicationServeurViewModel extends ViewModel {
    public static class Etat {
        public final boolean enCours;
        public final String message;
        public final ObservationPublique publication;
        Etat(boolean enCours, String message, ObservationPublique publication) {
            this.enCours = enCours; this.message = message; this.publication = publication;
        }
    }
    private final MutableLiveData<Etat> etat = new MutableLiveData<>(new Etat(false, "", null));
    public LiveData<Etat> getEtat() { return etat; }
    public void oublierResultat() { if (!etat.getValue().enCours) etat.setValue(new Etat(false, "", null)); }

    public void publier(Context contexte, long idLocal) {
        publier(contexte, idLocal, null);
    }

    /**
     * Publie une observation locale, avec audio et groupe optionnels, sans bloquer l'interface.
     */
    public void publier(Context contexte, long idLocal, String groupeId) {
        if (etat.getValue().enCours) return;
        Context application = contexte.getApplicationContext();
        SessionUtilisateur session = SessionUtilisateur.lire(application);
        if (session == null) {
            etat.setValue(new Etat(false, application.getString(R.string.connexion_necessaire_publication), null));
            return;
        }
        etat.setValue(new Etat(true, application.getString(R.string.publication_en_cours), null));
        new Thread(() -> {
            String message;
            ObservationPublique publication = null;
            try {
                Observation observation;
                EspeceDeclaree espece;
                String id;
                try (BaseObservations base = new BaseObservations(application)) {
                    observation = base.chercher(idLocal);
                    espece = base.lireEspece(idLocal);
                    if (observation == null) throw new IOException("Observation absente");
                    id = base.obtenirIdentifiantPublication(idLocal, session.getServeur(), session.getId());
                }
                byte[] photo = FichiersPhotos.preparerPourEnvoi(application, observation.getNomPhoto());
                byte[] audio = FichiersAudio.lirePourEnvoi(application, idLocal);
                ServeurApi api = new ServeurApi(session.getServeur());
                publication = api.publier(id, observation.getInformations(), photo, audio, groupeId, session);
                try (BaseObservations base = new BaseObservations(application)) {
                    base.marquerBrouillon(idLocal, session.getServeur(), session.getId(), false);
                }
                message = application.getString(R.string.observation_publiee);
                if (espece != null) {
                    try {
                        publication = publication.avecEspece(api.associerEspece(id, espece.identifiant, session));
                        message = application.getString(R.string.observation_publiee_avec_espece);
                    } catch (IOException | JSONException | SecurityException erreur) {
                        if (erreur instanceof ErreurApi && ((ErreurApi) erreur).getStatut() == 401
                                && session.getServeur().equals(ConfigurationServeur.lireAdresse(application))) SessionUtilisateur.effacer(application);
                        message = application.getString(R.string.publication_sans_espece);
                    }
                }
            } catch (ErreurApi erreur) {
                if (erreur.getStatut() == 401 && session.getServeur().equals(ConfigurationServeur.lireAdresse(application))) SessionUtilisateur.effacer(application);
                message = erreur.getMessage();
            } catch (JSONException erreur) {
                message = application.getString(R.string.erreur_reponse_serveur);
            } catch (IOException | SecurityException | SQLiteException erreur) {
                message = application.getString(R.string.erreur_publication_serveur);
            }
            if (!session.getServeur().equals(ConfigurationServeur.lireAdresse(application))) {
                publication = null;
                message = application.getString(R.string.serveur_modifie_publication);
            }
            etat.postValue(new Etat(false, message, publication));
        }).start();
    }
}
