package br.com.eifala.platform;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoint that identifies the API. It intentionally exposes only
 * product identity and version, never infrastructure details.
 */
@RestController
@RequestMapping("/api/v1/info")
@Tag(name = "Platform", description = "API identification")
class ApiInfoController {

    static final String PRODUCT_NAME = "Ei, fala!";
    static final String PRODUCT_DESCRIPTION = "Plataforma de atendimento inteligente";
    static final String UNKNOWN_VERSION = "unknown";

    private final ApiInfoResponse response;

    ApiInfoController(ObjectProvider<BuildProperties> buildProperties) {
        String version = buildProperties.stream()
                .map(BuildProperties::getVersion)
                .findFirst()
                .orElse(UNKNOWN_VERSION);
        this.response = new ApiInfoResponse(PRODUCT_NAME, PRODUCT_DESCRIPTION, version);
    }

    @GetMapping
    @Operation(summary = "Identify the API", description = "Returns the product name, description and API version.")
    ApiInfoResponse info() {
        return response;
    }

    record ApiInfoResponse(String name, String description, String version) {
    }
}
