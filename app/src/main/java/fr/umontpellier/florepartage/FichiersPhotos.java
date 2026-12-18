package fr.umontpellier.florepartage;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

/** Copie des photos et lecture des aperçus ; le fichier original reste inchangé. */
public final class FichiersPhotos {
    private static final int TAILLE_MAX_APERCU = 1200;

    private FichiersPhotos() {
    }

    public static File copier(Context contexte, Uri adresse) throws IOException {
        File copie = File.createTempFile("observation_", ".photo", contexte.getFilesDir());
        boolean terminee = false;
        try {
            try (InputStream entree = contexte.getContentResolver().openInputStream(adresse);
                 FileOutputStream sortie = new FileOutputStream(copie)) {
                if (entree == null) throw new IOException("Photo inaccessible");
                byte[] tampon = new byte[8192];
                int nombre;
                long total = 0;
                while ((nombre = entree.read(tampon)) != -1) {
                    sortie.write(tampon, 0, nombre);
                    total += nombre;
                }
                if (total == 0) throw new IOException("Photo vide");
            }
            terminee = true;
            return copie;
        } finally {
            if (!terminee && !copie.delete()) {
                android.util.Log.w("FichiersPhotos", "Copie incomplète non supprimée");
            }
        }
    }

    public static Bitmap lireApercu(ContentResolver fichiers, Uri adresse) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.Source source = ImageDecoder.createSource(fichiers, adresse);
            return ImageDecoder.decodeBitmap(source, (decodeur, informations, origine) -> {
                int largeur = informations.getSize().getWidth();
                int hauteur = informations.getSize().getHeight();
                decodeur.setTargetSampleSize(calculerReduction(largeur, hauteur));
                decodeur.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }

        // ImageDecoder existe depuis Android 9 ; les versions 7 et 8 utilisent BitmapFactory.
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream flux = fichiers.openInputStream(adresse)) {
            if (flux == null) throw new IOException("Fichier inaccessible");
            BitmapFactory.decodeStream(flux, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw new IOException("Image illisible");
        }

        options.inSampleSize = calculerReduction(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;

        Bitmap image;
        try (InputStream flux = fichiers.openInputStream(adresse)) {
            if (flux == null) throw new IOException("Fichier inaccessible");
            image = BitmapFactory.decodeStream(flux, null, options);
        }
        if (image == null) throw new IOException("Image illisible");

        // Sur Android 7/8, BitmapFactory ne corrige pas l'orientation EXIF automatiquement.
        int orientation = androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL;
        try (InputStream flux = fichiers.openInputStream(adresse)) {
            if (flux != null) orientation = new androidx.exifinterface.media.ExifInterface(flux).getAttributeInt(
                    androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException erreur) { /* Une image sans EXIF reste lisible. */ }
        Matrix rotation = new Matrix();
        switch (orientation) {
            case 2: rotation.setScale(-1, 1); break;
            case 3: rotation.setRotate(180); break;
            case 4: rotation.setScale(1, -1); break;
            case 5: rotation.setRotate(90); rotation.postScale(-1, 1); break;
            case 6: rotation.setRotate(90); break;
            case 7: rotation.setRotate(-90); rotation.postScale(-1, 1); break;
            case 8: rotation.setRotate(-90); break;
            default: return image;
        }
        Bitmap orientee = Bitmap.createBitmap(image, 0, 0, image.getWidth(), image.getHeight(), rotation, true);
        if (orientee != image) image.recycle();
        return orientee;
    }

    public static byte[] preparerPourEnvoi(Context contexte, String nomPhoto) throws IOException {
        Bitmap source = lireApercu(contexte.getContentResolver(), Uri.fromFile(new File(contexte.getFilesDir(), nomPhoto)));
        return compresser(source);
    }

    public static byte[] preparerPourIdentification(Context contexte, Uri adresse) throws IOException {
        return compresser(lireApercu(contexte.getContentResolver(), adresse));
    }

    private static byte[] compresser(Bitmap source) throws IOException {
        Bitmap image = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            Canvas dessin = new Canvas(image);
            dessin.drawColor(Color.WHITE);
            dessin.drawBitmap(source, 0, 0, null);
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            if (!image.compress(Bitmap.CompressFormat.JPEG, 90, sortie)) throw new IOException("Photo non préparée");
            return sortie.toByteArray();
        } finally { image.recycle(); source.recycle(); }
    }

    public static Bitmap decoderPhotoPublique(byte[] octets, boolean miniature) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(octets, 0, octets.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0 || options.outWidth > 2400 || options.outHeight > 2400
                || (long) options.outWidth * options.outHeight > 4_000_000) throw new IOException("Image publique invalide");
        int maximum = miniature ? 320 : 1200;
        options.inSampleSize = 1;
        while (options.outWidth / options.inSampleSize > maximum || options.outHeight / options.inSampleSize > maximum) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        Bitmap image = BitmapFactory.decodeByteArray(octets, 0, octets.length, options);
        if (image == null) throw new IOException("Image publique illisible");
        return image;
    }

    private static int calculerReduction(int largeur, int hauteur) {
        int facteur = 1;
        while (largeur / facteur > TAILLE_MAX_APERCU
                || hauteur / facteur > TAILLE_MAX_APERCU) {
            facteur *= 2;
        }
        return facteur;
    }
}
