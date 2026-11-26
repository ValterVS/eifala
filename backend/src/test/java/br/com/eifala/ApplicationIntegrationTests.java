package br.com.eifala;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Boots the full application against a real PostgreSQL (Testcontainers)
 * using the default, non-local configuration.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApplicationIntegrationTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private Flyway flyway;

	@Test
	void connectsToPostgresql() throws SQLException {
		try (Connection connection = dataSource.getConnection()) {
			assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
			assertThat(connection.getMetaData().getDatabaseMajorVersion()).isEqualTo(18);
		}
	}

	@Test
	void flywayManagesTheSchemaWithNoPendingMigrations() {
		assertThat(flyway.getConfiguration().getLocations())
				.extracting(Object::toString)
				.containsExactly("classpath:db/migration");
		assertThat(flyway.info().pending()).isEmpty();
	}

	@Test
	void exposesApiIdentification() {
		assertThat(mvc.get().uri("/api/v1/info"))
				.hasStatusOk()
				.bodyJson()
				.extractingPath("$.name").isEqualTo("Ei, fala!");
	}

	@Test
	void healthIsUpWithoutExposingDetails() {
		assertThat(mvc.get().uri("/actuator/health"))
				.hasStatusOk()
				.bodyJson()
				.isLenientlyEqualTo("{\"status\":\"UP\"}")
				.doesNotHavePath("$.components")
				.doesNotHavePath("$.details");
	}

	@Test
	void exposesLivenessAndReadinessProbes() {
		assertThat(mvc.get().uri("/actuator/health/liveness")).hasStatusOk();
		assertThat(mvc.get().uri("/actuator/health/readiness")).hasStatusOk();
	}

	@Test
	void doesNotExposeSensitiveManagementEndpoints() {
		for (String endpoint : new String[] { "env", "configprops", "beans", "heapdump", "loggers", "mappings" }) {
			// Anonymous callers are stopped by Spring Security before routing; authenticated ones find nothing.
			assertThat(mvc.get().uri("/actuator/" + endpoint)).hasStatus(HttpStatus.UNAUTHORIZED);
			assertThat(mvc.get().uri("/actuator/" + endpoint).with(user("qualquer"))).hasStatus(HttpStatus.NOT_FOUND);
		}
	}

	@Test
	void apiDocumentationIsDisabledByDefault() {
		for (String path : new String[] { "/v3/api-docs", "/swagger-ui/index.html" }) {
			assertThat(mvc.get().uri(path)).hasStatus(HttpStatus.UNAUTHORIZED);
			assertThat(mvc.get().uri(path).with(user("qualquer"))).hasStatus(HttpStatus.NOT_FOUND);
		}
	}

	@Test
	void unknownApiRoutesAreNotPublicByOmission() {
		assertThat(mvc.get().uri("/api/v1/qualquer-coisa")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post().uri("/api/v1/qualquer-coisa")).hasStatus(HttpStatus.FORBIDDEN);
	}

}
