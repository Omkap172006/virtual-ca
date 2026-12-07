package com.virtualca.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.Environment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseProfileConfigTest {

    private static final String SUPABASE_POOLER_URL =
            "jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void defaultProfile_resolvesToLocalPostgresAndSharesDatasourceWithFlyway() {
        contextRunner.run(context -> {
            Environment env = context.getEnvironment();
            assertEquals("jdbc:postgresql://localhost:5432/virtualca", env.getProperty("spring.datasource.url"));
            assertEquals("postgres", env.getProperty("spring.datasource.username"));
            assertEquals("org.postgresql.Driver", env.getProperty("spring.datasource.driver-class-name"));
            assertEquals("true", env.getProperty("spring.flyway.enabled"));
            assertNull(env.getProperty("spring.flyway.url"));
        });
    }

    @Test
    void prodProfile_resolvesToSupabaseSessionPoolerAndPassesValidation() {
        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "SPRING_DATASOURCE_URL=" + SUPABASE_POOLER_URL,
                        "SPRING_DATASOURCE_USERNAME=postgres.testref",
                        "SPRING_DATASOURCE_PASSWORD=test_secret_password_placeholder",
                        "JWT_SECRET=test_jwt_secret_placeholder_at_least_32_bytes_long"
                )
                .withUserConfiguration(ProdDatabaseConfigValidator.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    Environment env = context.getEnvironment();
                    String resolvedUrl = env.getProperty("spring.datasource.url");
                    assertEquals(SUPABASE_POOLER_URL, resolvedUrl);
                    assertNotNull(resolvedUrl);
                    assertFalse(resolvedUrl.contains("localhost"));
                    assertFalse(resolvedUrl.contains("127.0.0.1"));
                    assertEquals("org.postgresql.Driver", env.getProperty("spring.datasource.driver-class-name"));
                    assertEquals("true", env.getProperty("spring.flyway.enabled"));
                    assertEquals("false", env.getProperty("spring.flyway.baseline-on-migrate"));
                    assertNull(env.getProperty("spring.flyway.url"));
                });
    }

    @Test
    void prodProfile_missingDatasourceUrl_failsFastWithClearError() {
        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "SPRING_DATASOURCE_USERNAME=postgres.testref",
                        "SPRING_DATASOURCE_PASSWORD=super_secret_do_not_log",
                        "JWT_SECRET=test_jwt_secret_placeholder_at_least_32_bytes_long"
                )
                .withUserConfiguration(ProdDatabaseConfigValidator.class)
                .run(context -> {
                    Throwable failure = context.getStartupFailure();
                    assertNotNull(failure);
                    assertTrue(failure.getMessage().contains("SPRING_DATASOURCE_URL"));
                    assertFalse(failure.getMessage().contains("super_secret_do_not_log"));
                });
    }

    @Test
    void prodProfile_flywayUrlPointingToLocalhost_failsFast() {
        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "SPRING_DATASOURCE_URL=" + SUPABASE_POOLER_URL,
                        "SPRING_DATASOURCE_USERNAME=postgres.testref",
                        "SPRING_DATASOURCE_PASSWORD=test_secret_password_placeholder",
                        "JWT_SECRET=test_jwt_secret_placeholder_at_least_32_bytes_long",
                        "spring.flyway.url=jdbc:postgresql://localhost:5432/virtualca"
                )
                .withUserConfiguration(ProdDatabaseConfigValidator.class)
                .run(context -> {
                    Throwable failure = context.getStartupFailure();
                    assertNotNull(failure);
                    assertTrue(failure.getMessage().contains("spring.flyway.url"));
                });
    }

    @Test
    void validator_rejectsLocalhostFlywayOverrideDirectly() {
        org.springframework.mock.env.MockEnvironment env = new org.springframework.mock.env.MockEnvironment()
                .withProperty("spring.datasource.url", SUPABASE_POOLER_URL)
                .withProperty("spring.datasource.username", "postgres.testref")
                .withProperty("spring.datasource.password", "pass")
                .withProperty("spring.flyway.url", "jdbc:postgresql://127.0.0.1:5432/virtualca");

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> ProdDatabaseConfigValidator.validate(env));
        assertTrue(ex.getMessage().contains("spring.flyway.url"));
    }
}
