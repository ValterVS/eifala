package br.com.eifala;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Full application context against a real PostgreSQL (Testcontainers) with the Flyway migrations
 * applied and Hibernate in {@code validate} mode. All classes using it share one cached context.
 *
 * <p>Tests are not transactional: each repository call commits on its own, as in production, and
 * every test uses fresh random identifiers instead of cleaning the database.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@Import(TestcontainersConfiguration.class)
public @interface PersistenceIntegrationTest {
}
