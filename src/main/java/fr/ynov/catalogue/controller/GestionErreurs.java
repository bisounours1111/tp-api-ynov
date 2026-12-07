package fr.ynov.catalogue.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Map;

/**
 * Toutes les erreurs sortent au format Problem Details (RFC 9457, application/problem+json),
 * sans stack trace, nom de classe ni message technique.
 */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GestionErreurs.class);

    /** 400 avec la liste des champs invalides. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Requete invalide");
        List<Map<String, String>> erreurs = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> Map.of("champ", e.getField(), "message", String.valueOf(e.getDefaultMessage())))
                .toList();
        probleme.setProperty("erreurs", erreurs);
        return handleExceptionInternal(ex, probleme, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Tri sur une propriete inconnue (?sort=inexistant). */
    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail triInconnu(PropertyReferenceException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Critere de tri inconnu : " + ex.getPropertyName());
    }

    /** Modification concurrente detectee par le verrou optimiste. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail modificationConcurrente() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_FAILED,
                "Le produit a ete modifie depuis votre lecture");
    }

    /** Contrainte de base violee (par exemple une reference en double creee en parallele). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Conflit avec une donnee existante");
    }

    /** Filet de securite : l'erreur est journalisee, le client ne recoit qu'un message generique. */
    @ExceptionHandler(Exception.class)
    ProblemDetail erreurInterne(Exception ex) {
        LOG.error("Erreur non geree", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");
    }
}
