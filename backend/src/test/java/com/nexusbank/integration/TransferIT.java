package com.nexusbank.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferIT extends ApiIntegrationTest {
    @Test
    void smallTransferMovesMoneyOnceEvenIfRepeated() throws Exception {
        Customer from = register();
        Customer to = register();
        var body = transfer(from, to, 1000);

        var first = doPost("/api/transfers", from.token(), body);
        var replay = doPost("/api/transfers", from.token(), body);

        assertThat(first.body().get("status").asText()).isEqualTo("RECORDED");
        assertThat(replay.body().get("idempotentReplay").asBoolean()).isTrue();
        assertThat(balance(from)).isEqualByComparingTo("49000");
        assertThat(balance(to)).isEqualByComparingTo("51000");
    }

    @Test
    void heldTransferSettlesOnlyAfterReview() throws Exception {
        Customer from = register();
        Customer to = register();

        var held = doPost("/api/transfers", from.token(), transfer(from, to, 30000));
        assertThat(held.body().get("status").asText()).isEqualTo("HELD");
        assertThat(balance(from)).isEqualByComparingTo("50000");

        var reviewed = doPost("/api/reviews/" + held.body().get("transactionId").asText(),
                login("reviewer@nexusbank.demo"), Map.of("decision", "APPROVED", "notes", "Checked by test"));

        assertThat(reviewed.body().get("status").asText()).isEqualTo("RECORDED");
        assertThat(balance(from)).isEqualByComparingTo("20000");
        assertThat(balance(to)).isEqualByComparingTo("80000");
    }

    @Test
    void cannotSendFromSomeoneElsesAccount() throws Exception {
        Customer victim = register();
        Customer attacker = register();

        var response = doPost("/api/transfers", attacker.token(), transfer(victim, attacker, 100));

        assertThat(response.status()).isEqualTo(403);
        assertThat(balance(victim)).isEqualByComparingTo("50000");
    }

    @Test
    void ledgerStaysValidAfterTransfers() throws Exception {
        Customer from = register();
        doPost("/api/transfers", from.token(), transfer(from, register(), 500));

        var verification = doGet("/api/ledger/verify", login("auditor@nexusbank.demo"));

        assertThat(verification.body().get("valid").asBoolean()).isTrue();
    }

    private static Map<String, Object> transfer(Customer from, Customer to, int amount) {
        return Map.of("requestId", UUID.randomUUID(), "senderAccountId", from.accountId(),
                "receiverAccountNumber", to.accountNumber(), "amount", amount);
    }
}
