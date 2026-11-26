package br.com.eifala;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Clock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * Full application (production configuration, real PostgreSQL via Testcontainers, the complete Spring
 * Security and Spring Session filter chain) driven through MockMvc. The only replacement is the
 * application {@link Clock}, a {@link MutableClock}, so time-based rules can be tested deterministically.
 * All classes using it share one cached context.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, SecurityIntegrationTest.ClockOverride.class, SecurityFixtures.class })
public @interface SecurityIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    class ClockOverride {

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }
}
