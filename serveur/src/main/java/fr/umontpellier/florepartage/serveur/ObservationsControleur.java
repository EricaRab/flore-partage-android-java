package fr.umontpellier.florepartage.serveur;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Points d'entrée REST des observations : publication, fil, détail, suppression, carte et fichiers.
 */
@RestController
public class ObservationsControleur {
    private final ObservationsService observations;
    private final ComptesService comptes;

    public ObservationsControleur(ObservationsService observations, ComptesService comptes) {
        this.observations = observations;
        this.comptes = comptes;
    }

    @PutMapping(value = "/api/observations/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ObservationPublique> publier(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestPart("donnees") DemandeObservation donnees, @RequestPart("photo") MultipartFile photo,
            @RequestPart(value = "audio", required = false) MultipartFile audio,
            @RequestPart(value = "groupe", required = false) String groupe,
            @RequestPart(value = "brouillon", required = false) String brouillon) throws IOException {
        comptes.exigerCompte(autorisation); // Vérification avant de lire l'image en mémoire.
        if (photo.getSize() > PhotosServeur.MAX_OCTETS) throw new ErreurApi(413, "La photo dépasse la taille autorisée (4 Mo).");
        if (audio != null && audio.getSize() > 0) {
            if (audio.getSize() > AudiosServeur.MAX_OCTETS)
                throw new ErreurApi(413, "Le commentaire audio dépasse la taille autorisée (2 Mo).");
            if (audio.getContentType() == null || !audio.getContentType().startsWith("audio/mp4"))
                throw new ErreurApi(400, "Le commentaire audio doit être un fichier M4A.");
        }
        String groupeSaisi = groupe == null || groupe.trim().isEmpty() ? null : groupe.trim();
        ObservationsService.Publication resultat = observations.publier(autorisation, id, donnees,
                photo.getBytes(), audio == null || audio.getSize() == 0 ? null : audio.getBytes(),
                groupeSaisi, "true".equalsIgnoreCase(brouillon));
        return ResponseEntity.status(resultat.creee() ? 201 : 200).cacheControl(CacheControl.noStore()).body(resultat.observation());
    }

    public record MesObservations(java.util.List<ObservationPublique> observations) { }

    @GetMapping("/api/mes-observations")
    public ResponseEntity<MesObservations> mesObservations(
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new MesObservations(observations.mesObservations(autorisation)));
    }

    @PostMapping("/api/observations/{id}/publier")
    public ResponseEntity<ObservationPublique> publierBrouillon(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestParam(value = "groupe", required = false) String groupe) {
        String groupeSaisi = groupe == null || groupe.trim().isEmpty() ? null : groupe.trim();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(observations.publierBrouillon(autorisation, id, groupeSaisi));
    }

    @GetMapping("/api/observations")
    public PageObservations lister(@RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "graine", defaultValue = "0") long graine,
            @RequestParam(value = "lieu", required = false) String lieu,
            @RequestParam(value = "auteur", required = false) String auteur,
            @RequestParam(value = "dateDebut", required = false) String dateDebut,
            @RequestParam(value = "dateFin", required = false) String dateFin,
            @RequestParam(value = "latitude", required = false) Double latitude,
            @RequestParam(value = "longitude", required = false) Double longitude,
            @RequestParam(value = "rayonKm", required = false) Double rayonKm,
            @RequestParam(value = "espece", required = false) String espece,
            @RequestParam(value = "genre", required = false) String genre) {
        return observations.lister(page, graine, new CriteresRecherche(lieu, auteur, dateDebut, dateFin, latitude, longitude, rayonKm, espece, genre));
    }

    @GetMapping("/api/observations/{id}")
    public ObservationPublique detail(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return observations.chercher(id, autorisation);
    }

    @DeleteMapping("/api/observations/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        observations.supprimer(autorisation, id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/observations/{id}/similaires")
    public ResponseEntity<SimilairesPubliques> similaires(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new SimilairesPubliques(observations.similaires(id, autorisation)));
    }

    @GetMapping("/api/nouveautes")
    public Nouveautes nouveautes(@RequestParam(value = "depuis", defaultValue = "0") long depuis,
            @RequestParam(value = "lieu", required = false) String lieu,
            @RequestParam(value = "plante", required = false) String plante,
            @RequestHeader(value = "Authorization", required = false) String autorisation) {
        return observations.nouveautes(depuis, lieu, plante, autorisation);
    }

    @GetMapping("/api/carte")
    public CartePublique carte(
            @RequestParam(value = "lieu", required = false) String lieu,
            @RequestParam(value = "auteur", required = false) String auteur,
            @RequestParam(value = "dateDebut", required = false) String dateDebut,
            @RequestParam(value = "dateFin", required = false) String dateFin,
            @RequestParam(value = "latitude", required = false) Double latitude,
            @RequestParam(value = "longitude", required = false) Double longitude,
            @RequestParam(value = "rayonKm", required = false) Double rayonKm,
            @RequestParam(value = "espece", required = false) String espece,
            @RequestParam(value = "genre", required = false) String genre) {
        return new CartePublique(observations.carte(new CriteresRecherche(lieu, auteur, dateDebut, dateFin, latitude, longitude, rayonKm, espece, genre)));
    }

    @GetMapping("/api/observations/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) throws IOException {
        return image(id, false, autorisation);
    }

    @GetMapping("/api/observations/{id}/miniature")
    public ResponseEntity<Resource> miniature(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) throws IOException {
        return image(id, true, autorisation);
    }

    @GetMapping("/api/observations/{id}/audio")
    public ResponseEntity<Resource> audio(@PathVariable("id") String id,
            @RequestHeader(value = "Authorization", required = false) String autorisation) throws IOException {
        Path chemin = observations.audio(id, autorisation);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("audio/mp4")).contentLength(Files.size(chemin))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                .header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(chemin));
    }

    private ResponseEntity<Resource> image(String id, boolean miniature, String autorisation) throws IOException {
        Path chemin = observations.photo(id, miniature, autorisation);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).contentLength(Files.size(chemin))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                .header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(chemin));
    }
}
