package fr.umontpellier.florepartage;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.Locale;

/** Même présentation des informations pour une observation locale ou publique. */
public final class AffichageObservation {
    private AffichageObservation() { }
    public static void afficher(Activity ecran, InformationsObservation infos, Bitmap image) {
        TextView message = ecran.findViewById(R.id.messageDetail);
        message.setVisibility(image == null ? View.VISIBLE : View.GONE);
        if (image == null) message.setText(R.string.erreur_ouverture_photo);
        texte(ecran, R.id.detailNomPlante, infos.getNomPlante());
        texte(ecran, R.id.detailLieu, infos.getLieu());
        texte(ecran, R.id.detailDescription, infos.getDescription().isEmpty()
                ? ecran.getString(R.string.description_non_renseignee) : infos.getDescription());
        String debut = infos.getDateDebut(), fin = infos.getDateFin();
        String date = ecran.getString(R.string.date_non_renseignee);
        if (debut != null && fin != null) date = debut.equals(fin) ? DatesObservation.afficher(debut)
                : ecran.getString(R.string.periode_observation, DatesObservation.afficher(debut), DatesObservation.afficher(fin));
        texte(ecran, R.id.detailDateObservation, date);
        String coordonnees = ecran.getString(R.string.coordonnees_non_renseignees);
        if (infos.getLatitude() != null && infos.getLongitude() != null) {
            String valeurs = String.format(Locale.FRANCE, Boolean.TRUE.equals(infos.getLieuApproximatif()) ? "%.2f ; %.2f" : "%.6f ; %.6f",
                    infos.getLatitude(), infos.getLongitude());
            coordonnees = ecran.getString(R.string.coordonnees, valeurs);
        }
        texte(ecran, R.id.detailCoordonnees, coordonnees);
        Boolean approximatif = infos.getLieuApproximatif();
        ((TextView) ecran.findViewById(R.id.detailPrecision)).setText(approximatif == null ? R.string.precision_non_renseignee
                : approximatif ? R.string.lieu_approximatif : R.string.lieu_precis);
        texte(ecran, R.id.detailAcces, infos.getIndicationsAcces().isEmpty() ? ecran.getString(R.string.acces_non_renseigne) : infos.getIndicationsAcces());
        ImageView photo = ecran.findViewById(R.id.detailPhoto);
        photo.setImageBitmap(image);
        photo.setVisibility(image == null ? View.GONE : View.VISIBLE);
        ecran.findViewById(R.id.informationsObservation).setVisibility(View.VISIBLE);
    }

    public static void afficherEspece(Activity ecran, EspeceDeclaree espece, boolean publique) {
        TextView zone = ecran.findViewById(R.id.detailEspece);
        String valeur = ecran.getString(R.string.aucune_espece_associee);
        if (espece != null) {
            valeur = ecran.getString(publique ? R.string.espece_declaree_publique : R.string.espece_declaree_locale, espece.nomScientifique);
            if (espece.genre != null) valeur += "\n" + ecran.getString(R.string.genre_gbif, espece.genre);
            valeur += "\n" + ecran.getString(R.string.espece_source_declaree,
                    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, Locale.FRANCE).format(new java.util.Date(espece.associeeLe)));
        }
        zone.setText(valeur); zone.setVisibility(View.VISIBLE);
    }
    private static void texte(Activity ecran, int id, String valeur) { ((TextView) ecran.findViewById(id)).setText(valeur); }
}
