package br.com.eifala.identity;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.SecurityIntegrationTest;
import br.com.eifala.workspace.application.WorkspaceAccess;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Guards the multi-tab contract (docs/security.md, "Workspace explícito"): every endpoint that acts on a
 * workspace names it in its path as {@code {workspaceId}}, so the target of an operation is explicit and
 * authorized per request, never taken from the selection shared by all tabs of the session. The only
 * exception is the read-only {@code GET /api/v1/workspaces/current}.
 */
@SecurityIntegrationTest
class WorkspaceScopedEndpointContractTests {

    private static final Set<String> SESSION_SCOPED_EXCEPTIONS = Set.of("/api/v1/workspaces/current");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyWorkspaceScopedEndpointNamesItsWorkspaceInThePath() {
        List<String> scoped = new ArrayList<>();
        List<String> violations = new ArrayList<>();

        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (!takesWorkspaceAccess(handler)) {
                return;
            }
            for (String pattern : patterns(mapping)) {
                scoped.add(pattern);
                boolean explicit = pattern.contains("{workspaceId}");
                boolean allowedException = SESSION_SCOPED_EXCEPTIONS.contains(pattern)
                        && mapping.getMethodsCondition().getMethods().stream().allMatch(method -> method.name().equals("GET"));
                if (!explicit && !allowedException) {
                    violations.add(mapping.getMethodsCondition() + " " + pattern + " -> " + handler);
                }
            }
        });

        assertThat(scoped).contains("/api/v1/workspaces/{workspaceId}", "/api/v1/workspaces/current");
        assertThat(violations).as("workspace-scoped endpoints without {workspaceId} in the path").isEmpty();
    }

    private static boolean takesWorkspaceAccess(HandlerMethod handler) {
        return Arrays.stream(handler.getMethodParameters())
                .anyMatch(parameter -> WorkspaceAccess.class.equals(parameter.getParameterType()));
    }

    private static Set<String> patterns(RequestMappingInfo mapping) {
        return mapping.getPatternValues();
    }
}
