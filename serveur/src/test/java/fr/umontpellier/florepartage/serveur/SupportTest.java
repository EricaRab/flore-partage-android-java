package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Base des tests d'intégration : contexte Spring complet et nettoyage de la base avant chaque test. */
@SpringBootTest
public abstract class SupportTest {
    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    public void nettoyer() {
        jdbc.execute("TRUNCATE notifications, notification_subscriptions, comments, likes, reports, follows, group_memberships, observations,"
                + " groups, species, fcm_tokens, sessions, users CASCADE");
    }
}
