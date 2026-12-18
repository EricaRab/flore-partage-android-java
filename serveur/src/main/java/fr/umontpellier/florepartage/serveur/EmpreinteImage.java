package fr.umontpellier.florepartage.serveur;

import java.awt.image.BufferedImage;

/**
 * Empreinte visuelle légère d'une photo, sans modèle d'apprentissage :
 * un hash perceptuel (dHash 64 bits, structure clair/sombre) combiné à une
 * grille de couleurs moyennes 4 × 4. Deux photos sont rapprochées lorsque
 * leurs empreintes sont suffisamment proches. Les images uniformes (fond uni,
 * photo presque vide) sont jugées non informatives et ignorées.
 */
public final class EmpreinteImage {
    /** Seuil de similarité (0 à 1) à partir duquel deux empreintes sont rapprochées. */
    public static final double SEUIL = 0.86;
    private static final int ECHANTILLON = 64;
    private static final int COLONNES_HASH = 9;
    private static final int LIGNES_HASH = 8;
    private static final int GRILLE = 4;
    private static final double ECART_TYPE_MINIMUM = 8.0;

    private final long hash;
    private final double[] couleurs;
    private final boolean informative;

    private EmpreinteImage(long hash, double[] couleurs, boolean informative) {
        this.hash = hash;
        this.couleurs = couleurs;
        this.informative = informative;
    }

    public boolean estInformative() {
        return informative;
    }

    /** Calcule l'empreinte d'une image déjà décodée. */
    public static EmpreinteImage calculer(BufferedImage source) {
        int largeur = source.getWidth(), hauteur = source.getHeight();
        int[][] rouge = new int[ECHANTILLON][ECHANTILLON];
        int[][] vert = new int[ECHANTILLON][ECHANTILLON];
        int[][] bleu = new int[ECHANTILLON][ECHANTILLON];
        double[] luminance = new double[ECHANTILLON * ECHANTILLON];
        double somme = 0, carres = 0;
        int indice = 0, canaux = 0;
        for (int y = 0; y < ECHANTILLON; y++) {
            int sy = Math.min(hauteur - 1, (int) ((y + 0.5) * hauteur / ECHANTILLON));
            for (int x = 0; x < ECHANTILLON; x++) {
                int sx = Math.min(largeur - 1, (int) ((x + 0.5) * largeur / ECHANTILLON));
                int pixel = source.getRGB(sx, sy);
                int r = (pixel >> 16) & 0xFF, v = (pixel >> 8) & 0xFF, b = pixel & 0xFF;
                rouge[y][x] = r;
                vert[y][x] = v;
                bleu[y][x] = b;
                luminance[indice++] = 0.299 * r + 0.587 * v + 0.114 * b;
                somme += r + v + b;
                carres += (double) r * r + (double) v * v + (double) b * b;
                canaux += 3;
            }
        }
        // Variance calculée sur les trois canaux RVB : une image très colorée
        // mais de luminance uniforme reste ainsi considérée comme informative.
        double moyenne = somme / canaux;
        double variance = Math.max(0, carres / canaux - moyenne * moyenne);
        boolean informative = Math.sqrt(variance) >= ECART_TYPE_MINIMUM;

        double[][] cases = new double[LIGNES_HASH][COLONNES_HASH];
        int[][] comptes = new int[LIGNES_HASH][COLONNES_HASH];
        double[] grille = new double[GRILLE * GRILLE * 3];
        int[] comptesGrille = new int[GRILLE * GRILLE];
        for (int y = 0; y < ECHANTILLON; y++) {
            int ligne = y * LIGNES_HASH / ECHANTILLON;
            int ligneGrille = y * GRILLE / ECHANTILLON;
            for (int x = 0; x < ECHANTILLON; x++) {
                int colonne = x * COLONNES_HASH / ECHANTILLON;
                cases[ligne][colonne] += luminance[y * ECHANTILLON + x];
                comptes[ligne][colonne]++;
                int cellule = ligneGrille * GRILLE + x * GRILLE / ECHANTILLON;
                grille[cellule * 3] += rouge[y][x];
                grille[cellule * 3 + 1] += vert[y][x];
                grille[cellule * 3 + 2] += bleu[y][x];
                comptesGrille[cellule]++;
            }
        }
        for (int y = 0; y < LIGNES_HASH; y++)
            for (int x = 0; x < COLONNES_HASH; x++)
                if (comptes[y][x] > 0) cases[y][x] /= comptes[y][x];
        long empreinte = 0;
        for (int y = 0; y < LIGNES_HASH; y++) {
            for (int x = 0; x < COLONNES_HASH - 1; x++) {
                if (cases[y][x] > cases[y][x + 1]) empreinte |= 1L << (y * (COLONNES_HASH - 1) + x);
            }
        }
        for (int cellule = 0; cellule < GRILLE * GRILLE; cellule++) {
            int n = Math.max(1, comptesGrille[cellule]);
            grille[cellule * 3] /= n * 255.0;
            grille[cellule * 3 + 1] /= n * 255.0;
            grille[cellule * 3 + 2] /= n * 255.0;
        }
        return new EmpreinteImage(empreinte, grille, informative);
    }

    /**
     * Similarité entre deux empreintes : 55 % pour la structure (hash) et
     * 45 % pour la répartition des couleurs. Retourne 0 si l'une est vide.
     */
    public double similarite(EmpreinteImage autre) {
        if (!informative || autre == null || !autre.informative) return 0;
        double structure = 1.0 - Long.bitCount(hash ^ autre.hash) / 64.0;
        double somme = 0;
        for (int i = 0; i < couleurs.length; i++) {
            double ecart = couleurs[i] - autre.couleurs[i];
            somme += ecart * ecart;
        }
        double rms = Math.sqrt(somme / couleurs.length);
        double coloris = Math.max(0, 1.0 - rms / 0.5);
        return 0.55 * structure + 0.45 * coloris;
    }
}
