package fr.umontpellier.florepartage;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** Fichiers audio internes, nommés par identifiant d'observation locale. */
public final class FichiersAudio {
    public static final int MAX_OCTETS = 2 * 1024 * 1024;

    private FichiersAudio() { }

    public static File fichier(Context contexte, long observation) {
        return new File(contexte.getFilesDir(), "observation_" + observation + ".m4a");
    }

    public static boolean existe(Context contexte, long observation) {
        File fichier = fichier(contexte, observation);
        return fichier.isFile() && fichier.length() > 0;
    }

    public static byte[] lirePourEnvoi(Context contexte, long observation) throws IOException {
        File fichier = fichier(contexte, observation);
        if (!fichier.isFile() || fichier.length() == 0) return null;
        if (fichier.length() > MAX_OCTETS) throw new IOException("Commentaire audio trop long");
        try (FileInputStream entree = new FileInputStream(fichier);
             ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            byte[] tampon = new byte[8192];
            int nombre;
            while ((nombre = entree.read(tampon)) != -1) sortie.write(tampon, 0, nombre);
            return sortie.toByteArray();
        }
    }

    public static void supprimer(Context contexte, long observation) {
        File fichier = fichier(contexte, observation);
        if (fichier.exists() && !fichier.delete()) {
            android.util.Log.w("FichiersAudio", "Commentaire audio non supprimé");
        }
    }
}
