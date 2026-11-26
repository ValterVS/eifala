package br.com.eifala.workspace.presentation;

import br.com.eifala.platform.web.ApiProblems;
import br.com.eifala.workspace.application.WorkspaceAccessDeniedException;
import br.com.eifala.workspace.application.WorkspaceNotSelectedException;
import br.com.eifala.workspace.application.WorkspacePermissionDeniedException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Workspace authorization errors. A denied workspace is reported identically whether it does not exist,
 * belongs to someone else or was deactivated, so its existence is never revealed.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class WorkspaceAccessExceptionHandler {

    @ExceptionHandler(WorkspaceAccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleDenied() {
        return forbidden("workspace-access-denied", "Acesso à empresa negado",
                "Você não tem acesso a esta empresa.");
    }

    @ExceptionHandler(WorkspaceNotSelectedException.class)
    ResponseEntity<ProblemDetail> handleNotSelected() {
        return forbidden("workspace-not-selected", "Empresa não selecionada",
                "Selecione uma empresa para continuar.");
    }

    @ExceptionHandler(WorkspacePermissionDeniedException.class)
    ResponseEntity<ProblemDetail> handlePermissionDenied() {
        return forbidden("permission-denied", "Permissão insuficiente",
                "Seu papel nesta empresa não permite esta operação.");
    }

    private static ResponseEntity<ProblemDetail> forbidden(String type, String title, String detail) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiProblems.of(HttpStatus.FORBIDDEN, type, title, detail));
    }
}
