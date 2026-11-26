package br.com.eifala.identity.presentation;

import br.com.eifala.identity.infrastructure.security.SessionLoginService.InvalidCredentialsException;
import br.com.eifala.platform.web.ApiProblems;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Error responses of the authentication API. A failed login never says why it failed. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class AuthExceptionHandler {

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ProblemDetail> handleInvalidCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiProblems.of(HttpStatus.UNAUTHORIZED,
                "invalid-credentials", "Não foi possível entrar", "E-mail ou senha inválidos."));
    }
}
