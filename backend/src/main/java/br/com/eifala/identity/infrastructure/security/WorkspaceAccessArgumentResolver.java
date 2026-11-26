package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.workspace.application.WorkspaceAccess;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Supplies controller parameters of type {@link WorkspaceAccess}, always authorized against the
 * authenticated user's current membership:
 * <ul>
 *   <li>when the handler's path declares {@code {workspaceId}} (for example
 *       {@code /api/v1/workspaces/{workspaceId}/...}), that workspace is the explicit target of the
 *       operation and is authorized as such, whatever workspace the session has selected. This is the
 *       contract for every workspace-scoped resource (docs/security.md, "Workspace explícito");</li>
 *   <li>otherwise the workspace selected in the session is re-authorized (only
 *       {@code /api/v1/workspaces/current} works this way).</li>
 * </ul>
 * The request body, query string and headers are never used, so a client cannot choose the workspace by
 * sending an id anywhere else.
 */
final class WorkspaceAccessArgumentResolver implements HandlerMethodArgumentResolver {

    static final String WORKSPACE_PATH_VARIABLE = "workspaceId";

    private final SelectedWorkspaceSession selectedWorkspace;

    WorkspaceAccessArgumentResolver(SelectedWorkspaceSession selectedWorkspace) {
        this.selectedWorkspace = selectedWorkspace;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return WorkspaceAccess.class.equals(parameter.getParameterType());
    }

    @Override
    public WorkspaceAccess resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof SessionUser user)) {
            throw new AuthenticationCredentialsNotFoundException("authenticated session required");
        }
        String explicitWorkspace = pathVariables(webRequest).get(WORKSPACE_PATH_VARIABLE);
        if (explicitWorkspace != null) {
            return selectedWorkspace.authorizeExplicit(user, parseWorkspaceId(explicitWorkspace));
        }
        return selectedWorkspace.require(user, webRequest.getNativeRequest(HttpServletRequest.class));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> pathVariables(NativeWebRequest webRequest) {
        Object variables = webRequest.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
                RequestAttributes.SCOPE_REQUEST);
        return variables instanceof Map<?, ?> map ? (Map<String, String>) map : Map.of();
    }

    private static UUID parseWorkspaceId(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException invalid) {
            throw new TypeMismatchException(value, UUID.class);
        }
    }
}
