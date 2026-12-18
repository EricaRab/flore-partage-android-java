package fr.umontpellier.florepartage;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Dates civiles : stockage AAAA-MM-JJ, affichage JJ/MM/AAAA, sans heure ni fuseau stocké. */
public final class DatesObservation {
    private DatesObservation() { }

    public static String depuisCalendrier(int annee, int mois, int jour) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", annee, mois + 1, jour);
    }

    public static Calendar calendrier(String date) {
        Calendar calendrier = Calendar.getInstance();
        if (date != null) {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            format.setLenient(false);
            try {
                calendrier.setTime(format.parse(date));
            } catch (ParseException erreur) {
                // Date provenant d'une ancienne source invalide : ouvrir le calendrier à aujourd'hui.
            }
        }
        return calendrier;
    }

    public static String afficher(String date) {
        SimpleDateFormat stockage = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        stockage.setLenient(false);
        try {
            return new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(stockage.parse(date));
        } catch (ParseException erreur) {
            // Ne pas remplacer une date invalide par celle d'aujourd'hui dans une fiche.
            return date;
        }
    }
}
