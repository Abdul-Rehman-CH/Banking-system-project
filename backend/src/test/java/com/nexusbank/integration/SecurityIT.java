package com.nexusbank.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SecurityIT extends ApiIntegrationTest {
    @Test
    void healthIsPublic() throws Exception {
        assertThat(doGet("/api/health", null).status()).isEqualTo(200);
    }

    @Test
    void protectedRoutesNeedAToken() throws Exception {
        assertThat(doGet("/api/accounts", null).status()).isEqualTo(401);
    }

    @Test
    void customerCannotReadTheLedger() throws Exception {
        assertThat(doGet("/api/ledger/verify", register().token()).status()).isEqualTo(403);
    }

    @Test
    void weakPasswordIsRejected() throws Exception {
        var response = doPost("/api/auth/register", null,
                Map.of("fullName", "Weak", "email", "weak@test.dev", "password", "password"));

        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        var response = doPost("/api/auth/login", null,
                Map.of("email", "abdul@nexusbank.demo", "password", "Wrong@12345"));

        assertThat(response.status()).isEqualTo(401);
    }
}
