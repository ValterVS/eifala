package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.workspace.application.WorkspaceAccess;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Supplies controller parameters of type {@link WorkspaceAccess}, built only from the authenticated
 * session and the current membership. Nothing from the request body, query string or headers is used,
 * so a client cannot choose the workspace by sending a different id.
 */
final class WorkspaceAccessArgumentResolver implements HandlerMethodArgumentResolver {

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
        return selectedWorkspace.require(user, webRequest.getNativeRequest(HttpServletRequest.class));
    }
}
