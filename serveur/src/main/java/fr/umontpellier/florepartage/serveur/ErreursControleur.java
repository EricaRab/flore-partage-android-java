package fr.umontpellier.florepartage.serveur;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Traduction centralisée des exceptions en réponses JSON cohérentes.
 */
@RestControllerAdvice
public class ErreursControleur {
    @ExceptionHandler(ErreurApi.class)
    public ResponseEntity<Map<String, String>> erreurMetier(ErreurApi erreur) {
        return ResponseEntity.status(erreur.getStatut()).cacheControl(CacheControl.noStore())
                .body(Map.of("message", erreur.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> jsonInvalide() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .body(Map.of("message", "La demande est invalide."));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> photoTropGrande() {
        return ResponseEntity.status(413).cacheControl(CacheControl.noStore())
                .body(Map.of("message", "La photo dépasse la taille autorisée (4 Mo)."));
    }

    @ExceptionHandler({org.springframework.web.multipart.support.MissingServletRequestPartException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, String>> parametreInvalide() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .body(Map.of("message", "La demande est incomplète ou invalide."));
    }
}
