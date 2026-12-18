package fr.umontpellier.florepartage.serveur;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stockage et validation des commentaires audio M4A dans les fichiers privés du serveur.
 */
@Service
public class AudiosServeur {
    public static final int MAX_OCTETS = 2 * 1024 * 1024;
    private final Path dossier;

    public AudiosServeur(@Value("${flore.audios}") String repertoire) throws IOException {
        dossier = Path.of(repertoire).toAbsolutePath().normalize();
        Files.createDirectories(dossier);
    }

    public void verifier(byte[] audio) {
        if (audio == null || audio.length == 0) throw new ErreurApi(400, "Le commentaire audio est vide.");
        if (audio.length > MAX_OCTETS) throw new ErreurApi(413, "Le commentaire audio dépasse la taille autorisée (2 Mo).");
        if (audio.length < 12 || !"ftyp".equals(new String(audio, 4, 4, StandardCharsets.ISO_8859_1)))
            throw new ErreurApi(400, "Le commentaire audio doit être un fichier M4A.");
    }

    public void enregistrer(String id, byte[] audio) throws IOException {
        verifier(audio);
        Path destination = chemin(id);
        Path temporaire = Files.createTempFile(dossier, "audio-", ".tmp");
        try {
            Files.write(temporaire, audio);
            Files.move(temporaire, destination, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temporaire); }
    }

    public Path chemin(String id) {
        return dossier.resolve(UUID.fromString(id).toString() + ".m4a");
    }

    public void retirer(String id) throws IOException {
        Files.deleteIfExists(chemin(id));
    }
}
