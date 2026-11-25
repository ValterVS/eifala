package br.com.eifala.platform;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Documentation endpoints themselves are toggled by the
 * {@code springdoc.*} properties and are disabled outside the local profile.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI eifalaOpenApi(ObjectProvider<BuildProperties> buildProperties) {
        String version = buildProperties.stream()
                .map(BuildProperties::getVersion)
                .findFirst()
                .orElse(ApiInfoController.UNKNOWN_VERSION);
        return new OpenAPI().info(new Info()
                .title(ApiInfoController.PRODUCT_NAME + " API")
                .description(ApiInfoController.PRODUCT_DESCRIPTION)
                .version(version));
    }
}
