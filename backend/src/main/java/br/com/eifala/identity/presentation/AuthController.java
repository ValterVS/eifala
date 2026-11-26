package br.com.eifala.identity.presentation;

import br.com.eifala.identity.application.UserProfile;
import br.com.eifala.identity.application.UserProfiles;
import br.com.eifala.identity.application.WorkspaceSelection;
import br.com.eifala.identity.infrastructure.security.SelectedWorkspaceSession;
import br.com.eifala.identity.infrastructure.security.SessionLoginService;
import br.com.eifala.identity.infrastructure.security.SessionUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Session authentication and workspace selection API. Logout ({@code POST /api/v1/auth/logout}) is
 * handled by Spring Security's logout filter, not by this controller. The user is always taken from the
 * authenticated session; no endpoint accepts a user id or a role from the client.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Session login, CSRF token, identity and workspace selection")
class AuthController {

    private final SessionLoginService loginService;
    private final UserProfiles profiles;
    private final WorkspaceSelection workspaceSelection;
    private final SelectedWorkspaceSession selectedWorkspace;

    AuthController(SessionLoginService loginService, UserProfiles profiles, WorkspaceSelection workspaceSelection,
            SelectedWorkspaceSession selectedWorkspace) {
        this.loginService = loginService;
        this.profiles = profiles;
        this.workspaceSelection = workspaceSelection;
        this.selectedWorkspace = selectedWorkspace;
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

    /** Opens a session; when the user can access exactly one workspace, it is selected automatically. */
    @PostMapping("/login")
    @Operation(summary = "Log in with e-mail and password, opening a server-side session")
    AuthenticatedUserResponse login(@Valid @RequestBody LoginRequest login, HttpServletRequest request,
            HttpServletResponse response) {
        UUID userId = loginService.login(login.email(), login.password(), request, response);
        UserProfile profile = profiles.activeProfile(userId)
                .orElseThrow(SessionLoginService.InvalidCredentialsException::new);
        return AuthenticatedUserResponse.from(profile,
                selectedWorkspace.selectSingleAccessible(new SessionUser(userId), request));
    }

    @GetMapping("/me")
    @Operation(summary = "Identity of the authenticated user and the currently authorized workspace")
    ResponseEntity<AuthenticatedUserResponse> me(@AuthenticationPrincipal SessionUser user,
            HttpServletRequest request) {
        return profiles.activeProfile(user.userId())
                .map(profile -> AuthenticatedUserResponse.from(profile, selectedWorkspace.current(user, request)))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(401).build());
    }

    @GetMapping("/workspaces")
    @Operation(summary = "Active workspaces where the authenticated user has an active membership")
    List<AccessibleWorkspaceResponse> workspaces(@AuthenticationPrincipal SessionUser user) {
        return workspaceSelection.accessibleWorkspaces(user.userId()).stream()
                .map(AccessibleWorkspaceResponse::from)
                .toList();
    }

    @PutMapping("/workspace")
    @Operation(summary = "Select the workspace to work on (authorized against the current membership)")
    SelectedWorkspaceResponse selectWorkspace(@AuthenticationPrincipal SessionUser user,
            @Valid @RequestBody SelectWorkspaceRequest selection, HttpServletRequest request) {
        return SelectedWorkspaceResponse.from(selectedWorkspace.select(user, selection.workspaceId(), request));
    }
}
