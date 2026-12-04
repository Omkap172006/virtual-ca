package com.virtualca.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProdDatabaseConfigValidatorTest {

    @Test
    void validate_validSupabaseSessionPoolerUrl_passes() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.datasource.url",
                        "jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres?sslmode=require")
                .withProperty("spring.datasource.username", "postgres.exampleprojectref")
                .withProperty("spring.datasource.password", "example_placeholder_password");

        assertDoesNotThrow(() -> ProdDatabaseConfigValidator.validate(env));
    }

    @Test
    void validate_missingOrInvalidConfiguration_throwsClearError() {
        MockEnvironment missingUrl = new MockEnvironment()
                .withProperty("spring.datasource.username", "postgres.ref")
                .withProperty("spring.datasource.password", "pass");
        assertThrows(IllegalStateException.class, () -> ProdDatabaseConfigValidator.validate(missingUrl));

        MockEnvironment localhostUrl = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/virtualca")
                .withProperty("spring.datasource.username", "postgres")
                .withProperty("spring.datasource.password", "pass");
        assertThrows(IllegalStateException.class, () -> ProdDatabaseConfigValidator.validate(localhostUrl));

        MockEnvironment disabledSsl = new MockEnvironment()
                .withProperty("spring.datasource.url",
                        "jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres?sslmode=disable")
                .withProperty("spring.datasource.username", "postgres.ref")
                .withProperty("spring.datasource.password", "pass");
        assertThrows(IllegalStateException.class, () -> ProdDatabaseConfigValidator.validate(disabledSsl));

        MockEnvironment nonPostgres = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:testdb")
                .withProperty("spring.datasource.username", "sa")
                .withProperty("spring.datasource.password", "pass");
        assertThrows(IllegalStateException.class, () -> ProdDatabaseConfigValidator.validate(nonPostgres));

        MockEnvironment missingPassword = new MockEnvironment()
                .withProperty("spring.datasource.url",
                        "jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres?sslmode=require")
                .withProperty("spring.datasource.username", "postgres.ref")
                .withProperty("spring.datasource.password", "${SPRING_DATASOURCE_PASSWORD}");
        assertThrows(IllegalStateException.class, () -> ProdDatabaseConfigValidator.validate(missingPassword));
    }
}
