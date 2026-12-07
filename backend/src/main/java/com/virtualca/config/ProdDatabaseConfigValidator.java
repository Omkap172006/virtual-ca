package com.virtualca.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.util.Locale;

/**
 * Validates production database configuration before DataSource/Flyway initialization
 * so missing, localhost, or non-SSL configurations fail fast with a clear error.
 */
@Configuration
@Profile("prod")
public class ProdDatabaseConfigValidator implements BeanFactoryPostProcessor, EnvironmentAware {

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        validate(environment);
    }

    public static void validate(Environment env) {
        if (env == null) {
            throw new IllegalStateException("Production environment is not available for database validation.");
        }

        String url = resolveProperty(env, "spring.datasource.url", "SPRING_DATASOURCE_URL");
        if (isMissingOrUnresolved(url)) {
            throw new IllegalStateException(
                    "SPRING_DATASOURCE_URL must be configured when the 'prod' profile is active.");
        }

        String lowerUrl = url.trim().toLowerCase(Locale.ROOT);
        if (!lowerUrl.startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException(
                    "SPRING_DATASOURCE_URL must be a valid PostgreSQL JDBC URL starting with 'jdbc:postgresql://'.");
        }
        if (lowerUrl.contains("://localhost") || lowerUrl.contains("://127.0.0.1")) {
            throw new IllegalStateException(
                    "SPRING_DATASOURCE_URL must not point to localhost or 127.0.0.1 in production.");
        }
        if (lowerUrl.contains("sslmode=disable") || lowerUrl.contains("ssl=false")) {
            throw new IllegalStateException(
                    "SSL must not be disabled in SPRING_DATASOURCE_URL for production database connections.");
        }

        String username = resolveProperty(env, "spring.datasource.username", "SPRING_DATASOURCE_USERNAME");
        if (isMissingOrUnresolved(username)) {
            throw new IllegalStateException(
                    "SPRING_DATASOURCE_USERNAME must be configured when the 'prod' profile is active.");
        }

        String password = resolveProperty(env, "spring.datasource.password", "SPRING_DATASOURCE_PASSWORD");
        if (isMissingOrUnresolved(password)) {
            throw new IllegalStateException(
                    "SPRING_DATASOURCE_PASSWORD must be configured when the 'prod' profile is active.");
        }

        String flywayUrl = env.getProperty("spring.flyway.url", "");
        if (!flywayUrl.isBlank()) {
            String lowerFlywayUrl = flywayUrl.trim().toLowerCase(Locale.ROOT);
            if (!lowerFlywayUrl.startsWith("jdbc:postgresql://")) {
                throw new IllegalStateException(
                        "spring.flyway.url must be a valid PostgreSQL JDBC URL starting with 'jdbc:postgresql://' when set.");
            }
            if (lowerFlywayUrl.contains("://localhost") || lowerFlywayUrl.contains("://127.0.0.1")) {
                throw new IllegalStateException(
                        "spring.flyway.url must not point to localhost or 127.0.0.1 in production.");
            }
            if (lowerFlywayUrl.contains("sslmode=disable") || lowerFlywayUrl.contains("ssl=false")) {
                throw new IllegalStateException(
                        "SSL must not be disabled in spring.flyway.url for production database connections.");
            }
        }
    }

    private static String resolveProperty(Environment env, String key, String envVarName) {
        try {
            return env.getProperty(key, "");
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    envVarName + " must be configured when the 'prod' profile is active.", ex);
        }
    }

    private static boolean isMissingOrUnresolved(String value) {
        return value == null || value.isBlank() || (value.contains("${") && value.contains("}"));
    }
}
