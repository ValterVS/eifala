package br.com.eifala.platform;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Time source of the application layer (the domain receives instants as parameters). Tests replace it
 * to make time-dependent rules, such as session duration, deterministic. Scheduling is enabled for
 * periodic maintenance tasks (expired sessions, audit retention).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
