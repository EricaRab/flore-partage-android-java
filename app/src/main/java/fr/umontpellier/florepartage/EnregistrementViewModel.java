package fr.umontpellier.florepartage;

import android.content.Context;
import android.database.sqlite.SQLiteException;
import android.net.Uri;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.io.File;
import java.io.IOException;

/** Conserve l'opération d'enregistrement pendant une rotation, sans garder l'activité. */
public class EnregistrementViewModel extends ViewModel {
    public static final long EN_COURS = 0;
    public static final long ERREUR = -1;
    private final MutableLiveData<Long> resultat = new MutableLiveData<>();

    // null : rien à enregistrer ; 0 : en cours ; -1 : erreur ; > 0 : identifiant créé.
    public LiveData<Long> getResultat() { return resultat; }

    public boolean estEnCours() {
        return Long.valueOf(EN_COURS).equals(resultat.getValue());
    }

    public void acquitterErreur() { resultat.setValue(null); }

    /**
     * Copie la photo et insère l'observation locale hors du thread principal.
     */
    public void enregistrer(Context contexte, Uri photo, InformationsObservation informations) {
        Long etat = resultat.getValue();
        if (etat != null && etat >= EN_COURS) return;
        resultat.setValue(EN_COURS);
        Context application = contexte.getApplicationContext();

        new Thread(() -> {
            File copie = null;
            long id;
            try (BaseObservations base = new BaseObservations(application)) {
                copie = FichiersPhotos.copier(application, photo);
                SessionUtilisateur session = SessionUtilisateur.lire(application);
                id = base.ajouter(informations, copie.getName(), session == null ? null : session.getId());
                enregistrerBrouillon(application, base, id, copie.getName(), informations);
            } catch (IOException | SecurityException | SQLiteException erreur) {
                // Si l'insertion échoue, ne pas laisser la copie sans observation associée.
                if (copie != null && !copie.delete()) {
                    Log.w("Enregistrement", "Copie inutilisée non supprimée");
                }
                Log.e("Enregistrement", "Observation non enregistrée", erreur);
                resultat.postValue(ERREUR);
                return;
            }
            resultat.postValue(id);
        }).start();
    }

    /**
     * Envoie aussi le brouillon au serveur quand un compte est connecté, pour le
     * retrouver sur n'importe quel appareil. Un échec réseau laisse la copie locale.
     */
    private void enregistrerBrouillon(Context application, BaseObservations base, long id,
                                      String nomPhoto, InformationsObservation informations) {
        SessionUtilisateur session = SessionUtilisateur.lire(application);
        if (session == null || !session.getServeur().equals(ConfigurationServeur.lireAdresse(application))) return;
        try {
            String uuid = base.obtenirIdentifiantPublication(id, session.getServeur(), session.getId());
            byte[] photo = FichiersPhotos.preparerPourEnvoi(application, nomPhoto);
            new ServeurApi(session.getServeur()).publier(uuid, informations, photo, null, null, session, true);
            base.marquerBrouillon(id, session.getServeur(), session.getId(), true);
        } catch (IOException | org.json.JSONException | SecurityException erreur) {
            Log.w("Enregistrement", "Brouillon conservé localement, envoi différé", erreur);
        }
    }
}
