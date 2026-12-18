package fr.umontpellier.florepartage;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import org.json.JSONException;
import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/** ListView recycle les lignes ; les images sont relues depuis un petit cache, sans bloquer le défilement. */
public class PublicationsAdapter extends ArrayAdapter<ObservationPublique> implements AutoCloseable {
    private final ServeurApi api;
    private final SessionUtilisateur session;
    private final int disposition;
    private final Function<ObservationPublique, String> sousTitre;
    private final ExecutorService chargements = Executors.newFixedThreadPool(2);
    private final Handler interfacePrincipale = new Handler(Looper.getMainLooper());
    private final HashSet<String> enCours = new HashSet<>(), echecs = new HashSet<>(), identifiants = new HashSet<>();
    private boolean ferme;
    private boolean masquerAuteur;
    private Ouverture ouverture;
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(4096) {
        @Override protected int sizeOf(String cle, Bitmap image) { return image.getByteCount() / 1024 + 1; }
    };

    /** Action déclenchée quand l'utilisateur touche une publication. */
    public interface Ouverture { void ouvrir(ObservationPublique observation); }

    public void setOuverture(Ouverture ouverture) { this.ouverture = ouverture; }

    /** Masque « Par untel » quand la liste ne contient que mes propres publications. */
    public void setMasquerAuteur(boolean masquer) {
        if (this.masquerAuteur == masquer) return;
        this.masquerAuteur = masquer;
        notifyDataSetChanged();
    }

    public PublicationsAdapter(Context contexte, String adresse) {
        this(contexte, adresse, null, R.layout.ligne_publication);
    }

    public PublicationsAdapter(Context contexte, String adresse, SessionUtilisateur session) {
        this(contexte, adresse, session, R.layout.ligne_publication);
    }

    public PublicationsAdapter(Context contexte, String adresse, int disposition) {
        this(contexte, adresse, null, disposition);
    }

    public PublicationsAdapter(Context contexte, String adresse, SessionUtilisateur session, int disposition) {
        this(contexte, adresse, session, disposition, null);
    }

    public PublicationsAdapter(Context contexte, String adresse, SessionUtilisateur session, int disposition,
                               Function<ObservationPublique, String> sousTitre) {
        super(contexte, disposition);
        this.api = new ServeurApi(adresse);
        this.session = session;
        this.disposition = disposition;
        this.sousTitre = sousTitre;
    }

    public void ajouter(ObservationPublique observation) {
        if (identifiants.add(observation.getId())) add(observation);
    }

    @Override public void clear() {
        super.clear();
        identifiants.clear();
    }

    @Override public View getView(int position, View ligne, ViewGroup parent) {
        if (ligne == null) ligne = LayoutInflater.from(getContext()).inflate(disposition, parent, false);
        ObservationPublique observation = getItem(position);
        ((TextView) ligne.findViewById(R.id.plantePublique)).setText(observation.getInformations().getNomPlante());
        ((TextView) ligne.findViewById(R.id.lieuPublic)).setText(observation.getInformations().getLieu());
        TextView auteur = ligne.findViewById(R.id.auteurPublic);
        if (auteur != null) {
            auteur.setText(getContext().getString(R.string.auteur_observation, observation.getAuteurPseudo()));
            auteur.setVisibility(masquerAuteur ? View.GONE : View.VISIBLE);
        }
        TextView date = ligne.findViewById(R.id.datePublication);
        if (date != null) {
            if (observation.getPublieeLe() > 0) {
                date.setText(DateFormat.getDateInstance(DateFormat.SHORT, Locale.FRANCE)
                        .format(new Date(observation.getPublieeLe())));
                date.setVisibility(View.VISIBLE);
            } else {
                date.setText("");
                date.setVisibility(View.GONE);
            }
        }
        View options = ligne.findViewById(R.id.boutonOptionsPublication);
        if (options != null) {
            options.setVisibility(ouverture == null ? View.GONE : View.VISIBLE);
            options.setFocusable(false);
            options.setFocusableInTouchMode(false);
            options.setOnClickListener(vue -> afficherOptions(vue, observation));
        }
        ligne.setOnClickListener(ouverture == null ? null : vue -> ouverture.ouvrir(observation));
        ligne.setClickable(ouverture != null);
        TextView raison = ligne.findViewById(R.id.raisonSimilaire);
        if (raison != null) {
            String texte = sousTitre == null ? null : sousTitre.apply(observation);
            raison.setText(texte == null ? "" : texte);
            raison.setVisibility(texte == null || texte.isEmpty() ? View.GONE : View.VISIBLE);
        }
        ImageView photo = ligne.findViewById(R.id.miniaturePublique);
        Bitmap image = images.get(observation.getId());
        if (image != null) photo.setImageBitmap(image);
        else {
            photo.setImageResource(android.R.drawable.ic_menu_gallery);
            chargerImage(observation.getId());
        }
        return ligne;
    }

    private void afficherOptions(View ancre, ObservationPublique observation) {
        PopupMenu menu = new PopupMenu(getContext(), ancre);
        menu.getMenu().add(0, 1, 0, R.string.ouvrir_observation);
        menu.getMenu().add(0, 2, 1, R.string.partager_observation);
        menu.setOnMenuItemClickListener(element -> {
            if (element.getItemId() == 1) {
                getContext().startActivity(new Intent(getContext(), DetailPublicActivity.class)
                        .putExtra(DetailPublicActivity.EXTRA_ID, observation.getId()));
                return true;
            }
            if (element.getItemId() == 2) {
                String texte = getContext().getString(R.string.partage_observation,
                        observation.getInformations().getNomPlante(), observation.getInformations().getLieu());
                Intent partage = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, texte);
                getContext().startActivity(Intent.createChooser(partage,
                        getContext().getString(R.string.partager_observation)));
                return true;
            }
            return false;
        });
        menu.show();
    }

    private void chargerImage(String id) {
        if (ferme || enCours.contains(id) || echecs.contains(id)) return;
        enCours.add(id);
        chargements.execute(() -> {
            Bitmap image = null;
            try { image = FichiersPhotos.decoderPhotoPublique(api.lirePhoto(id, true, session), true); }
            catch (IOException | JSONException | SecurityException erreur) { /* Icône conservée ; le détail pourra être réessayé. */ }
            Bitmap resultat = image;
            interfacePrincipale.post(() -> {
                if (ferme) return;
                enCours.remove(id);
                if (resultat != null) images.put(id, resultat);
                else echecs.add(id);
                notifyDataSetChanged();
            });
        });
    }

    @Override public void close() {
        ferme = true;
        chargements.shutdownNow();
        images.evictAll();
    }
}
