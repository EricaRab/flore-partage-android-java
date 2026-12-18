package fr.umontpellier.florepartage;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Conserve la recherche et les pages pendant la rotation, sans conserver d'activité. */
public class FilPublicViewModel extends ViewModel {
    public static final class Etat {
        public final boolean enCours, suite;
        public final String adresse, erreur;
        public final CriteresRecherche criteres;
        public final List<ObservationPublique> observations;
        public final List<AuteurPublic> auteurs;
        public final List<ChoixBotanique> botaniques;
        public final long graine, total;
        public final int page;
        Etat(boolean enCours, boolean suite, String adresse, String erreur, CriteresRecherche criteres,
             List<ObservationPublique> observations, List<AuteurPublic> auteurs, List<ChoixBotanique> botaniques, long graine, long total, int page) {
            this.enCours = enCours; this.suite = suite; this.adresse = adresse; this.erreur = erreur; this.criteres = criteres;
            this.observations = observations; this.auteurs = auteurs; this.graine = graine; this.total = total; this.page = page;
            this.botaniques = botaniques;
        }
    }
    private final MutableLiveData<Etat> etat = new MutableLiveData<>(new Etat(false, false, "", "", CriteresRecherche.aucun(),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 0, 0, -1));
    private final Handler interfacePrincipale = new Handler(Looper.getMainLooper());
    private int generation;
    private boolean initialise;
    public LiveData<Etat> getEtat() { return etat; }

    public void initialiser(Context contexte, CriteresRecherche criteres) {
        if (initialise && ConfigurationServeur.lireAdresse(contexte).equals(etat.getValue().adresse)) return;
        initialise = true;
        charger(contexte, criteres, true);
    }
    public void appliquer(Context contexte, CriteresRecherche criteres) { charger(contexte, criteres, true); }
    /**
     * Recharge la page courante avec une nouvelle graine si demandé.
     */
    public void actualiser(Context contexte) { charger(contexte, etat.getValue().criteres, true); }
    public void suite(Context contexte) {
        if (etat.getValue().suite) charger(contexte, etat.getValue().criteres, false);
    }

    private void charger(Context contexte, CriteresRecherche criteres, boolean recommencer) {
        Context application = contexte.getApplicationContext();
        Etat avant = etat.getValue();
        String adresse;
        try { adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(application)); }
        catch (IllegalArgumentException erreur) {
            etat.setValue(new Etat(false, false, "", application.getString(R.string.configurer_serveur_compte), criteres,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), 0, 0, -1));
            return;
        }
        if (avant.enCours && adresse.equals(avant.adresse)) return;
        boolean nouveau = recommencer || !adresse.equals(avant.adresse);
        long graine = nouveau ? new Random().nextLong() : avant.graine;
        int page = nouveau ? 0 : avant.page + 1, numero = ++generation;
        List<ObservationPublique> precedentes = nouveau ? Collections.emptyList() : avant.observations;
        List<AuteurPublic> auteursPrecedents = adresse.equals(avant.adresse) ? avant.auteurs : Collections.emptyList();
        List<ChoixBotanique> botaniquesPrecedents = adresse.equals(avant.adresse) ? avant.botaniques : Collections.emptyList();
        Etat attente = new Etat(true, !nouveau && avant.suite, adresse, "", criteres, precedentes, auteursPrecedents,
                botaniquesPrecedents, graine, nouveau ? 0 : avant.total, page - 1);
        etat.setValue(attente);
        new Thread(() -> {
            ArrayList<ObservationPublique> observations = new ArrayList<>(precedentes);
            ArrayList<AuteurPublic> auteurs = new ArrayList<>(auteursPrecedents);
            ArrayList<ChoixBotanique> botaniques = new ArrayList<>(botaniquesPrecedents);
            boolean suite = false;
            long total = attente.total;
            String erreur = "";
            try {
                JSONObject reponse = new ServeurApi(adresse).listerObservations(page, graine, criteres);
                JSONObject echo = reponse.optJSONObject("criteres");
                if ((echo == null && !criteres.estVide()) || ((criteres.espece != null || criteres.genre != null)
                        && (echo == null || !echo.has("espece") || !echo.has("genre")))) {
                    erreur = application.getString(R.string.serveur_filtres_indisponibles);
                } else {
                    if (echo != null && !criteres.equals(CriteresRecherche.depuisJson(echo))) throw new JSONException("Critères non confirmés");
                    JSONArray liste = reponse.getJSONArray("observations");
                    total = reponse.getLong("total");
                    if (liste.length() > 20 || reponse.getInt("page") != page || total < 0) throw new JSONException("Page invalide");
                    HashSet<String> ids = new HashSet<>();
                    for (ObservationPublique observation : observations) ids.add(observation.getId());
                    for (int i = 0; i < liste.length(); i++) {
                        ObservationPublique observation = ObservationPublique.depuisJson(liste.getJSONObject(i));
                        if (ids.add(observation.getId())) observations.add(observation);
                    }
                    suite = reponse.getBoolean("suite");
                    JSONArray choix = reponse.optJSONArray("auteurs");
                    JSONArray choixBotaniques = reponse.optJSONArray("botaniques");
                    if (choixBotaniques != null) {
                        botaniques.clear();
                        for (int i = 0; i < choixBotaniques.length(); i++) botaniques.add(new ChoixBotanique(choixBotaniques.getJSONObject(i)));
                    }
                    if (choix != null) {
                        auteurs.clear();
                        for (int i = 0; i < choix.length(); i++) {
                            JSONObject auteur = choix.getJSONObject(i);
                            String id = auteur.getString("id");
                            if (!UUID.fromString(id).toString().equals(id)) throw new JSONException("Auteur invalide");
                            auteurs.add(new AuteurPublic(id, auteur.getString("pseudo")));
                        }
                    }
                }
            } catch (ErreurApi exception) { erreur = exception.getMessage(); }
            catch (JSONException | IllegalArgumentException exception) { erreur = application.getString(R.string.erreur_reponse_serveur); }
            catch (IOException | SecurityException exception) { erreur = application.getString(R.string.erreur_connexion_serveur); }
            boolean succes = erreur.isEmpty();
            Etat resultat = new Etat(false, succes ? suite : attente.suite, adresse, erreur, criteres,
                    succes ? Collections.unmodifiableList(observations) : precedentes,
                    succes ? Collections.unmodifiableList(auteurs) : auteursPrecedents,
                    succes ? Collections.unmodifiableList(botaniques) : botaniquesPrecedents,
                    graine, succes ? total : attente.total, succes ? page : attente.page);
            interfacePrincipale.post(() -> {
                if (numero == generation) etat.setValue(resultat);
            });
        }).start();
    }
    @Override protected void onCleared() { generation++; }
}
