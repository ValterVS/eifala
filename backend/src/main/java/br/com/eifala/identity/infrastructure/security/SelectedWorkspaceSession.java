package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.WorkspaceSelection;
import br.com.eifala.workspace.application.WorkspaceAccess;
import br.com.eifala.workspace.application.WorkspaceAccessDeniedException;
import br.com.eifala.workspace.application.WorkspaceNotSelectedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Keeps the selected workspace id in the server-side session and turns it into a freshly authorized
 * {@link WorkspaceAccess} on each use. The stored id is a preference, never a grant: when the
 * re-authorization fails the selection is removed and the request is denied.
 *
 * <p>The session is shared by all tabs of a browser, so selecting another workspace in one tab changes
 * it for the others. Future state-changing endpoints must name their target workspace explicitly and
 * check it with {@link WorkspaceAccess#requireSameWorkspace}.
 */
@Component
public class SelectedWorkspaceSession {

    private final WorkspaceSelection selection;

    SelectedWorkspaceSession(WorkspaceSelection selection) {
        this.selection = selection;
    }

    /**
     * Authorizes and stores a selection requested by the client. A denied request leaves any previous
     * selection as it was; that selection is re-authorized on its next use anyway.
     */
    public WorkspaceAccess select(SessionUser user, UUID workspaceId, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new IllegalStateException("authenticated request without session");
        }
        WorkspaceAccess access = selection.select(user.userId(), workspaceId);
        session.setAttribute(SessionAttributes.SELECTED_WORKSPACE, access.workspaceId().toString());
        return access;
    }

    /** Selects the only accessible workspace right after login, when there is exactly one. */
    public Optional<WorkspaceAccess> selectSingleAccessible(SessionUser user, HttpServletRequest request) {
        Optional<WorkspaceAccess> access = selection.selectSingleAccessible(user.userId());
        access.ifPresent(granted -> request.getSession().setAttribute(SessionAttributes.SELECTED_WORKSPACE,
                granted.workspaceId().toString()));
        return access;
    }

    /**
     * Re-authorizes the stored selection.
     *
     * @throws WorkspaceNotSelectedException when nothing is selected
     * @throws WorkspaceAccessDeniedException when access was revoked (the selection is then removed)
     */
    public WorkspaceAccess require(SessionUser user, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        UUID selected = selectedId(session).orElseThrow(WorkspaceNotSelectedException::new);
        try {
            return selection.reauthorize(user.userId(), selected);
        } catch (WorkspaceAccessDeniedException denied) {
            session.removeAttribute(SessionAttributes.SELECTED_WORKSPACE);
            throw denied;
        }
    }

    /** Like {@link #require}, but empty instead of failing when there is no valid selection. */
    public Optional<WorkspaceAccess> current(SessionUser user, HttpServletRequest request) {
        try {
            return Optional.of(require(user, request));
        } catch (WorkspaceNotSelectedException | WorkspaceAccessDeniedException none) {
            return Optional.empty();
        }
    }

    private static Optional<UUID> selectedId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionAttributes.SELECTED_WORKSPACE);
        if (!(value instanceof String id)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException corrupted) {
            session.removeAttribute(SessionAttributes.SELECTED_WORKSPACE);
            return Optional.empty();
        }
    }
}
