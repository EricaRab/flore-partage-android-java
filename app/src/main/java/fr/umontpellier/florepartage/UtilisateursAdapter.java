package fr.umontpellier.florepartage;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;

/** Associe un membre de la communauté à une ligne avec son bouton de suivi. */
public class UtilisateursAdapter extends ArrayAdapter<ProfilPublic> {
    public interface Action { void basculer(ProfilPublic profil); }

    private final Action action;

    public UtilisateursAdapter(Context contexte, Action action) {
        super(contexte, R.layout.ligne_utilisateur);
        this.action = action;
    }

    @Override
    public View getView(int position, View ligne, ViewGroup parent) {
        if (ligne == null) {
            ligne = LayoutInflater.from(getContext()).inflate(
                    R.layout.ligne_utilisateur, parent, false);
        }
        ProfilPublic profil = getItem(position);
        ((TextView) ligne.findViewById(R.id.nomUtilisateur)).setText(profil.getPseudo());
        ((TextView) ligne.findViewById(R.id.resumeUtilisateur)).setText(
                getContext().getString(R.string.membre_resume,
                        profil.getObservations(), profil.getAbonnes()));
        Button bouton = ligne.findViewById(R.id.boutonSuivreUtilisateur);
        bouton.setEnabled(true);
        if (profil.estMoi()) {
            bouton.setText(R.string.membre_moi);
            bouton.setEnabled(false);
            bouton.setOnClickListener(null);
        } else {
            bouton.setText(profil.estSuivi() ? R.string.ne_plus_suivre : R.string.suivre);
            bouton.setOnClickListener(v -> action.basculer(profil));
        }
        return ligne;
    }
}
