package fr.umontpellier.florepartage.serveur;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.UUID;

/** Critères du fil public : lieu, dates, auteur, rayon et espèce. */
public record CriteresRecherche(String lieu, String auteur, String dateDebut, String dateFin,
                               Double latitude, Double longitude, Double rayonKm, String espece, String genre) {
    public CriteresRecherche(String lieu, String auteur, String dateDebut, String dateFin, Double latitude, Double longitude, Double rayonKm) {
        this(lieu, auteur, dateDebut, dateFin, latitude, longitude, rayonKm, null, null);
    }
    public CriteresRecherche {
        lieu = lieu == null ? "" : lieu.trim();
        auteur = option(auteur);
        dateDebut = option(dateDebut);
        dateFin = option(dateFin);
        espece = option(espece); genre = option(genre);
        for (String cle : new String[]{espece, genre}) if (cle != null && !cle.matches("[1-9][0-9]{0,14}"))
            throw new ErreurApi(400, "L’identifiant d’espèce ou de genre est invalide.");
        if (lieu.length() > 200) throw new ErreurApi(400, "Le lieu recherché est trop long.");
        if (auteur != null) {
            try {
                if (!UUID.fromString(auteur).toString().equals(auteur)) throw new IllegalArgumentException();
            } catch (IllegalArgumentException erreur) { throw new ErreurApi(400, "L’auteur recherché est invalide."); }
        }
        LocalDate debut = date(dateDebut), fin = date(dateFin);
        if (debut != null && fin != null && fin.isBefore(debut)) {
            throw new ErreurApi(400, "La fin de la période précède son début.");
        }
        boolean centrePresent = latitude != null || longitude != null || rayonKm != null;
        if (centrePresent && (latitude == null || longitude == null || rayonKm == null
                || !Double.isFinite(latitude) || !Double.isFinite(longitude) || !Double.isFinite(rayonKm)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180 || rayonKm <= 0 || rayonKm > 20000)) {
            throw new ErreurApi(400, "Renseignez un centre valide et un rayon supérieur à 0, jusqu’à 20 000 km.");
        }
    }

    public static CriteresRecherche aucun() { return new CriteresRecherche("", null, null, null, null, null, null); }

    public boolean correspond(ObservationPublique observation) {
        DemandeObservation infos = observation.informations();
        if (!lieu.isEmpty() && !normaliser(infos.lieu()).contains(normaliser(lieu))) return false;
        if (auteur != null && !auteur.equals(observation.auteurId())) return false;
        // Une période publiée correspond dès qu'elle recoupe la période recherchée.
        if (dateDebut != null && infos.dateFin().compareTo(dateDebut) < 0) return false;
        if (dateFin != null && infos.dateDebut().compareTo(dateFin) > 0) return false;
        EspeceDeclaree annotation = observation.espece();
        if (espece != null && (annotation == null || !espece.equals(annotation.identifiant()))) return false;
        if (genre != null && (annotation == null || !genre.equals(annotation.identifiantGenre()))) return false;
        return rayonKm == null || distanceKm(latitude, longitude, infos.latitude(), infos.longitude()) <= rayonKm + 1e-9;
    }

    static double distanceKm(double latitudeA, double longitudeA, double latitudeB, double longitudeB) {
        double differenceLatitude = Math.toRadians(latitudeB - latitudeA);
        double differenceLongitude = Math.toRadians(longitudeB - longitudeA);
        double a = Math.pow(Math.sin(differenceLatitude / 2), 2)
                + Math.cos(Math.toRadians(latitudeA)) * Math.cos(Math.toRadians(latitudeB))
                * Math.pow(Math.sin(differenceLongitude / 2), 2);
        a = Math.max(0, Math.min(1, a));
        return 6371.0088 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replace("’", "'").replace("œ", "oe").replaceAll("\\s+", " ").trim();
    }

    private static String option(String texte) { return texte == null || texte.trim().isEmpty() ? null : texte.trim(); }
    private static LocalDate date(String texte) {
        if (texte == null) return null;
        try {
            if (!texte.matches("\\d{4}-\\d{2}-\\d{2}")) throw new IllegalArgumentException();
            LocalDate date = LocalDate.parse(texte);
            if (date.getYear() < 1) throw new IllegalArgumentException();
            return date;
        } catch (DateTimeParseException erreur) { throw new ErreurApi(400, "Une date de recherche est invalide."); }
        catch (IllegalArgumentException erreur) { throw new ErreurApi(400, "Utilisez une date de recherche au format AAAA-MM-JJ."); }
    }
}
