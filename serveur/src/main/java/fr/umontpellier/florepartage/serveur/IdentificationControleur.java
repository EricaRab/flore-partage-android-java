package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Point d'entrée REST d'identification d'une photo par Pl@ntNet.
 */
@RestController
public class IdentificationControleur {
    private final PlantNetClient plantnet;
    private final ComptesService comptes;

    public IdentificationControleur(PlantNetClient plantnet, ComptesService comptes) {
        this.plantnet = plantnet;
        this.comptes = comptes;
    }

    @PostMapping(value = "/api/identification", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IdentificationPublique> identifier(
            @RequestHeader(value = "Authorization", required = false) String autorisation,
            @RequestPart("photo") MultipartFile photo) throws IOException {
        comptes.exigerCompte(autorisation);
        if (photo.getSize() > PhotosServeur.MAX_OCTETS)
            throw new ErreurApi(413, "La photo dépasse la taille autorisée (4 Mo).");
        String type = photo.getContentType();
        if (type == null || (!type.startsWith("image/jpeg") && !type.startsWith("image/png")))
            throw new ErreurApi(400, "La photo doit être une image JPEG ou PNG.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new IdentificationPublique(plantnet.identifier(photo.getBytes())));
    }
}
