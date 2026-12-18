package fr.umontpellier.florepartage;

import android.content.Intent;
import org.json.JSONException;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.Objects;

/** Valeurs d'une recherche, indépendantes des vues. Le serveur les valide à nouveau. */
public final class CriteresRecherche {
    public final String lieu, auteur, dateDebut, dateFin, espece, genre;
    public final Double latitude, longitude, rayonKm;

    public CriteresRecherche(String lieu, String auteur, String dateDebut, String dateFin,
                            Double latitude, Double longitude, Double rayonKm) {
        this(lieu, auteur, dateDebut, dateFin, latitude, longitude, rayonKm, null, null);
    }
    public CriteresRecherche(String lieu, String auteur, String dateDebut, String dateFin,
                            Double latitude, Double longitude, Double rayonKm, String espece, String genre) {
        this.lieu = lieu == null ? "" : lieu.trim();
        this.auteur = option(auteur); this.dateDebut = option(dateDebut); this.dateFin = option(dateFin);
        this.latitude = latitude; this.longitude = longitude; this.rayonKm = rayonKm;
        this.espece = option(espece); this.genre = option(genre);
    }
    private static String option(String texte) { return texte == null || texte.trim().isEmpty() ? null : texte.trim(); }
    public static CriteresRecherche aucun() { return new CriteresRecherche("", null, null, null, null, null, null); }
    public boolean estVide() { return lieu.isEmpty() && auteur == null && dateDebut == null && dateFin == null
            && latitude == null && longitude == null && rayonKm == null && espece == null && genre == null; }

    public String parametres() throws UnsupportedEncodingException {
        StringBuilder texte = new StringBuilder();
        ajouter(texte, "lieu", lieu.isEmpty() ? null : lieu);
        ajouter(texte, "auteur", auteur); ajouter(texte, "dateDebut", dateDebut); ajouter(texte, "dateFin", dateFin);
        ajouter(texte, "latitude", latitude); ajouter(texte, "longitude", longitude); ajouter(texte, "rayonKm", rayonKm);
        ajouter(texte, "espece", espece); ajouter(texte, "genre", genre);
        return texte.toString();
    }
    private void ajouter(StringBuilder texte, String cle, Object valeur) throws UnsupportedEncodingException {
        if (valeur != null) texte.append('&').append(cle).append('=').append(URLEncoder.encode(valeur.toString(), "UTF-8"));
    }

    public Intent ecrireDans(Intent intention) {
        intention.putExtra("recherche.lieu", lieu).putExtra("recherche.auteur", auteur)
                .putExtra("recherche.debut", dateDebut).putExtra("recherche.fin", dateFin)
                .putExtra("recherche.espece", espece).putExtra("recherche.genre", genre);
        if (latitude != null) intention.putExtra("recherche.latitude", latitude.doubleValue());
        if (longitude != null) intention.putExtra("recherche.longitude", longitude.doubleValue());
        if (rayonKm != null) intention.putExtra("recherche.rayon", rayonKm.doubleValue());
        return intention;
    }
    public static CriteresRecherche lireDepuis(Intent intention) {
        if (intention == null) return aucun();
        return new CriteresRecherche(intention.getStringExtra("recherche.lieu"), intention.getStringExtra("recherche.auteur"),
                intention.getStringExtra("recherche.debut"), intention.getStringExtra("recherche.fin"),
                intention.hasExtra("recherche.latitude") ? intention.getDoubleExtra("recherche.latitude", 0) : null,
                intention.hasExtra("recherche.longitude") ? intention.getDoubleExtra("recherche.longitude", 0) : null,
                intention.hasExtra("recherche.rayon") ? intention.getDoubleExtra("recherche.rayon", 0) : null,
                intention.getStringExtra("recherche.espece"), intention.getStringExtra("recherche.genre"));
    }
    public static CriteresRecherche depuisJson(JSONObject objet) throws JSONException {
        return new CriteresRecherche(objet.getString("lieu"), nullable(objet, "auteur"), nullable(objet, "dateDebut"), nullable(objet, "dateFin"),
                objet.isNull("latitude") ? null : objet.getDouble("latitude"),
                objet.isNull("longitude") ? null : objet.getDouble("longitude"),
                objet.isNull("rayonKm") ? null : objet.getDouble("rayonKm"), nullable(objet, "espece"), nullable(objet, "genre"));
    }
    private static String nullable(JSONObject objet, String cle) throws JSONException { return objet.isNull(cle) ? null : objet.getString(cle); }
    @Override public boolean equals(Object autre) {
        if (!(autre instanceof CriteresRecherche)) return false;
        CriteresRecherche c = (CriteresRecherche) autre;
        return lieu.equals(c.lieu) && Objects.equals(auteur, c.auteur) && Objects.equals(dateDebut, c.dateDebut)
                && Objects.equals(dateFin, c.dateFin) && Objects.equals(latitude, c.latitude)
                && Objects.equals(longitude, c.longitude) && Objects.equals(rayonKm, c.rayonKm)
                && Objects.equals(espece, c.espece) && Objects.equals(genre, c.genre);
    }
    @Override public int hashCode() { return Objects.hash(lieu, auteur, dateDebut, dateFin, latitude, longitude, rayonKm, espece, genre); }
}
