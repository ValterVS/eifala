package br.com.eifala.platform;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Verifies the OpenAPI document when documentation is enabled, as it is in the local profile.
 */
@SpringBootTest(properties = { "springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocumentationTests {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void publishesOpenApiDocumentWithOfficialName() {
        var result = mvc.get().uri("/v3/api-docs");

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.info.title").isEqualTo("Ei, fala! API");
        assertThat(result).bodyJson().hasPath("$.paths['/api/v1/info']");
    }

    @Test
    void servesSwaggerUi() {
        assertThat(mvc.get().uri("/swagger-ui/index.html")).hasStatusOk();
    }
}
