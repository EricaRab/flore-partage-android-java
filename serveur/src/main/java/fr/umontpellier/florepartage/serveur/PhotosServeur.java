package fr.umontpellier.florepartage.serveur;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Validation, orientation, miniature et stockage des photos dans les fichiers privés du serveur.
 * Calcule aussi à la demande l'empreinte visuelle des photos pour la recherche par similarité.
 */
@Service
public class PhotosServeur {
    public static final int MAX_OCTETS = 4 * 1024 * 1024;
    private final Path dossier;
    private final Map<String, EmpreinteImage> empreintes = new ConcurrentHashMap<>();
    public record Images(byte[] photo, byte[] miniature) { }

    public PhotosServeur(@Value("${flore.photos}") String repertoire) throws IOException {
        dossier = Path.of(repertoire).toAbsolutePath().normalize();
        Files.createDirectories(dossier);
    }

    /**
     * Décode, réoriente, redimensionne et nettoie les métadonnées d'une photo.
     */
    public Images preparer(byte[] octets) throws IOException {
        if (octets.length == 0) throw new ErreurApi(400, "Choisissez une photo lisible.");
        if (octets.length > MAX_OCTETS) throw new ErreurApi(413, "La photo dépasse la taille autorisée (4 Mo).");
        BufferedImage image;
        try (var entree = new MemoryCacheImageInputStream(new ByteArrayInputStream(octets))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(entree);
            if (!lecteurs.hasNext()) throw new ErreurApi(400, "La photo doit être une image JPEG ou PNG.");
            ImageReader lecteur = lecteurs.next();
            try {
                String format = lecteur.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
                    throw new ErreurApi(400, "La photo doit être une image JPEG ou PNG.");
                }
                lecteur.setInput(entree, true, true);
                int largeur = lecteur.getWidth(0), hauteur = lecteur.getHeight(0);
                if (largeur <= 0 || hauteur <= 0 || largeur > 4096 || hauteur > 4096
                        || (long) largeur * hauteur > 16_000_000) {
                    throw new ErreurApi(400, "Les dimensions de la photo sont trop grandes.");
                }
                image = lecteur.read(0);
            } finally { lecteur.dispose(); }
        } catch (javax.imageio.IIOException erreur) {
            throw new ErreurApi(400, "La photo est illisible ou incomplète.");
        }
        if (image == null) throw new ErreurApi(400, "La photo est illisible.");
        return new Images(jpeg(image, 1200), jpeg(image, 320));
    }

    private byte[] jpeg(BufferedImage source, int maximum) throws IOException {
        double rapport = Math.min(1.0, maximum / (double) Math.max(source.getWidth(), source.getHeight()));
        BufferedImage image = new BufferedImage(Math.max(1, (int) Math.round(source.getWidth() * rapport)),
                Math.max(1, (int) Math.round(source.getHeight() * rapport)), BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = image.createGraphics();
        try {
            dessin.setColor(Color.WHITE);
            dessin.fillRect(0, 0, image.getWidth(), image.getHeight());
            dessin.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            dessin.drawImage(source, 0, 0, image.getWidth(), image.getHeight(), null);
        } finally { dessin.dispose(); }
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "JPEG", sortie)) throw new IOException("Encodeur JPEG absent");
        return sortie.toByteArray();
    }

    public void enregistrer(String id, Images images) throws IOException {
        ecrire(chemin(id, false), images.photo());
        ecrire(chemin(id, true), images.miniature());
        empreintes.remove(id);
    }

    /**
     * Empreinte visuelle de la miniature (ou, à défaut, de la photo complète).
     * Retourne {@code null} si la photo est absente ou illisible.
     */
    public EmpreinteImage empreinte(String id) {
        EmpreinteImage connue = empreintes.get(id);
        if (connue != null) return connue;
        try {
            Path miniature = chemin(id, true), complete = chemin(id, false);
            Path source = Files.isRegularFile(miniature) ? miniature
                    : Files.isRegularFile(complete) ? complete : null;
            if (source == null) return null;
            BufferedImage image = ImageIO.read(source.toFile());
            if (image == null) return null;
            EmpreinteImage calculee = EmpreinteImage.calculer(image);
            if (calculee.estInformative()) empreintes.put(id, calculee);
            return calculee;
        } catch (IOException | IllegalArgumentException erreur) {
            return null;
        }
    }

    private void ecrire(Path destination, byte[] contenu) throws IOException {
        Path temporaire = Files.createTempFile(dossier, "envoi-", ".tmp");
        try {
            Files.write(temporaire, contenu);
            Files.move(temporaire, destination, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temporaire); }
    }

    public Path chemin(String id, boolean miniature) {
        // Le nom reçu du fichier multipart n'est jamais utilisé comme chemin.
        String identifiant = UUID.fromString(id).toString();
        return dossier.resolve(identifiant + (miniature ? "-mini.jpg" : ".jpg"));
    }

    public void retirer(String id) throws IOException {
        empreintes.remove(id);
        Files.deleteIfExists(chemin(id, false));
        Files.deleteIfExists(chemin(id, true));
    }
}
