package fr.umontpellier.florepartage;

import android.content.Context;

import java.net.URI;
import java.net.URISyntaxException;

/** Seule l'adresse du serveur est conservée ici, pas des données d'observation. */
public final class ConfigurationServeur {
    private ConfigurationServeur() { }

    public static String lireAdresse(Context contexte) {
        String defaut = "https://flore-partage-serveur.onrender.com";
        return contexte.getSharedPreferences("serveur", Context.MODE_PRIVATE)
                .getString("adresse", defaut);
    }

    public static void enregistrer(Context contexte, String adresse) {
        String normalisee = normaliser(adresse);
        if (!normalisee.equals(lireAdresse(contexte))) SessionUtilisateur.effacer(contexte);
        contexte.getSharedPreferences("serveur", Context.MODE_PRIVATE)
                .edit().putString("adresse", normalisee).apply();
    }

    public static String normaliser(String texte) {
        try {
            URI adresse = new URI(texte.trim());
            boolean https = "https".equalsIgnoreCase(adresse.getScheme());
            boolean httpDebug = BuildConfig.DEBUG && "http".equalsIgnoreCase(adresse.getScheme());
            String chemin = adresse.getPath();
            if (texte.length() > 500 || (!https && !httpDebug) || adresse.getHost() == null
                    || adresse.getUserInfo() != null || adresse.getQuery() != null
                    || adresse.getFragment() != null || adresse.getPort() == 0
                    || adresse.getPort() > 65535 || adresse.getPort() < -1
                    || (chemin != null && !chemin.isEmpty() && !chemin.equals("/"))) {
                throw new IllegalArgumentException("Adresse de serveur invalide");
            }
            String resultat = adresse.toASCIIString();
            return resultat.endsWith("/") ? resultat.substring(0, resultat.length() - 1) : resultat;
        } catch (URISyntaxException erreur) {
            throw new IllegalArgumentException("Adresse de serveur invalide", erreur);
        }
    }
}
