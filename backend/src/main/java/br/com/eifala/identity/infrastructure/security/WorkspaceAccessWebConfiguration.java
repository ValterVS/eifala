package br.com.eifala.identity.infrastructure.security;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers the resolver that gives controllers an authorized {@link br.com.eifala.workspace.application.WorkspaceAccess}. */
@Configuration(proxyBeanMethods = false)
class WorkspaceAccessWebConfiguration implements WebMvcConfigurer {

    private final SelectedWorkspaceSession selectedWorkspace;

    WorkspaceAccessWebConfiguration(SelectedWorkspaceSession selectedWorkspace) {
        this.selectedWorkspace = selectedWorkspace;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new WorkspaceAccessArgumentResolver(selectedWorkspace));
    }
}
