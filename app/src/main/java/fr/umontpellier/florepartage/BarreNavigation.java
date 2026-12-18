package fr.umontpellier.florepartage;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.Toast;

/** Barre de navigation du bas et icônes de la barre du haut des écrans principaux. */
final class BarreNavigation {
    private BarreNavigation() {
    }

    /** Relie les onglets et marque comme sélectionné celui de l'écran courant. */
    static void installer(Activity activite, int ongletActif) {
        lier(activite, R.id.navAccueil, AccueilActivity.class, ongletActif);
        lier(activite, R.id.navFil, FilPublicActivity.class, ongletActif);
        lier(activite, R.id.navObserver, PublicationActivity.class, ongletActif);
        lier(activite, R.id.navCarnet, ListeObservationsActivity.class, ongletActif);
        lier(activite, R.id.navGroupes, GroupesActivity.class, ongletActif);
        ouvrir(activite, R.id.barreCloche, NotificationsActivity.class);
        ouvrir(activite, R.id.barreCompte, CompteActivity.class);
    }

    private static void lier(Activity activite, int id, Class<?> cible, int ongletActif) {
        View onglet = activite.findViewById(id);
        if (onglet == null) {
            return;
        }
        onglet.setSelected(id == ongletActif);
        if (id != ongletActif) {
            onglet.setOnClickListener(vue -> aller(activite, cible));
        }
    }

    private static void ouvrir(Activity activite, int id, Class<?> cible) {
        View bouton = activite.findViewById(id);
        if (bouton != null) {
            bouton.setOnClickListener(vue -> activite.startActivity(new Intent(activite, cible)));
        }
    }

    private static void aller(Activity activite, Class<?> cible) {
        if (cible == PublicationActivity.class && SessionUtilisateur.lire(activite) == null) {
            Toast.makeText(activite, R.string.connexion_necessaire_creation, Toast.LENGTH_LONG).show();
            activite.startActivity(new Intent(activite, CompteActivity.class));
            return;
        }
        Intent intention = new Intent(activite, cible);
        if (cible == AccueilActivity.class) {
            // Retour à l'accueil existant : on vide les écrans empilés au-dessus.
            intention.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activite.startActivity(intention);
            return;
        }
        activite.startActivity(intention);
        // Un onglet remplace l'autre ; le formulaire d'observation s'ajoute par-dessus.
        if (!(activite instanceof AccueilActivity) && cible != PublicationActivity.class) {
            activite.finish();
        }
    }
}
