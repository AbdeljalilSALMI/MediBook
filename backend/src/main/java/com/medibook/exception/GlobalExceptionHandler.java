package com.medibook.exception;

import com.medibook.dto.Api.Problem;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import java.util.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Problem> validation(MethodArgumentNotValidException ex) {
        Map<String,String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> errors.put(e.getField(), "Champ invalide ou manquant."));
        return ResponseEntity.badRequest().body(new Problem(400,"Vérifiez les champs indiqués.",errors));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Problem> handle(Exception ex) {
        return switch (ex) {
            case EmailAlreadyExistsException e -> error(409,"Cette adresse e-mail est déjà utilisée.");
            case ResourceNotFoundException e -> error(404,"Ressource introuvable.");
            case AvailabilityOverlapException e -> error(409,"Ce créneau chevauche une disponibilité existante.");
            case AppointmentConflictException e -> error(409,e.getMessage());
            case DuplicateResourceException e -> error(409,"Ce nom est déjà utilisé.");
            case AccountNotApprovedException e -> error(403,e.getMessage());
            case AccountStateException e -> error(409,e.getMessage());
            case AuthenticationException e -> error(401,"E-mail ou mot de passe incorrect.");
            case AccessDeniedException e -> error(403,"Accès non autorisé pour ce rôle.");
            case IllegalArgumentException e -> error(400,"Paramètres invalides.");
            case org.springframework.beans.TypeMismatchException t -> error(400,"Paramètres invalides.");
            case org.springframework.web.ErrorResponse e -> error(e.getStatusCode().value(),"Requête incorrecte.");
            default -> error(500,"Une erreur interne est survenue.");
        };
    }

    private ResponseEntity<Problem> error(int code, String message) {
        return ResponseEntity.status(code).body(new Problem(code,message,Map.of()));
    }
}
