package br.com.eifala.identity.presentation;

import br.com.eifala.identity.application.UserProfiles;
import br.com.eifala.identity.infrastructure.security.SessionLoginService;
import br.com.eifala.identity.infrastructure.security.SessionUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Session authentication API. Logout ({@code POST /api/v1/auth/logout}) is handled by Spring
 * Security's logout filter, not by this controller.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Session login, CSRF token and authenticated identity")
class AuthController {

    private final SessionLoginService loginService;
    private final UserProfiles profiles;

    AuthController(SessionLoginService loginService, UserProfiles profiles) {
        this.loginService = loginService;
        this.profiles = profiles;
    }

    /**
     * Issues the CSRF token cookie ({@code XSRF-TOKEN}) the frontend must echo in the
     * {@code X-XSRF-TOKEN} header of every state-changing request, login included.
     */
    @GetMapping("/csrf")
    @Operation(summary = "Issue the CSRF token cookie")
    ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken(); // loading the deferred token writes the cookie
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with e-mail and password, opening a server-side session")
    AuthenticatedUserResponse login(@Valid @RequestBody LoginRequest login, HttpServletRequest request,
            HttpServletResponse response) {
        UUID userId = loginService.login(login.email(), login.password(), request, response);
        return profiles.activeProfile(userId)
                .map(AuthenticatedUserResponse::from)
                .orElseThrow(SessionLoginService.InvalidCredentialsException::new);
    }

    @GetMapping("/me")
    @Operation(summary = "Identity of the authenticated user")
    ResponseEntity<AuthenticatedUserResponse> me(@AuthenticationPrincipal SessionUser user) {
        return profiles.activeProfile(user.userId())
                .map(AuthenticatedUserResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(401).build());
    }
}
