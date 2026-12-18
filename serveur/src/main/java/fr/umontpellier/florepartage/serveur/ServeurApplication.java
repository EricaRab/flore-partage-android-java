package fr.umontpellier.florepartage.serveur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/**
 * Point d'entrée Spring Boot du serveur Flore Partage.
 */
@SpringBootApplication
public class ServeurApplication {
    public static void main(String[] arguments) {
        SpringApplication.run(ServeurApplication.class, arguments);
    }

    @Bean
    public Clock horloge() {
        return Clock.systemUTC();
    }
}
