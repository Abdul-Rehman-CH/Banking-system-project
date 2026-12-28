package com.nexusbank.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class KametiIT extends ApiIntegrationTest {
    @Test
    void fullGroupAutoPaysAndPaysOutTheFirstMember() throws Exception {
        Customer creator = register();
        Customer joiner = register();
        String group = create(creator, 5000);

        var joined = doPost("/api/kameti/" + group + "/join", joiner.token(), null);

        assertThat(joined.status()).isEqualTo(200);
        assertThat(joined.body().get("currentCycle").asInt()).isEqualTo(2);
        assertThat(balance(creator)).isEqualByComparingTo("55000");
        assertThat(balance(joiner)).isEqualByComparingTo("45000");
    }

    @Test
    void lowBalanceNeedsApproval() throws Exception {
        Customer creator = register();
        Customer joiner = register();
        String group = create(creator, 30000); // auto-pay needs 60,000; new customers have 50,000
        doPost("/api/kameti/" + group + "/join", joiner.token(), null);

        assertThat(doGet("/api/kameti", joiner.token()).body().get("pendingApprovals")).hasSize(1);
        assertThat(balance(joiner)).isEqualByComparingTo("50000");

        for (Customer member : List.of(creator, joiner)) {
            var paid = doPost("/api/kameti/" + group + "/contribute", member.token(),
                    Map.of("requestId", UUID.randomUUID(), "sourceAccountId", member.accountId()));
            assertThat(paid.status()).isEqualTo(200);
        }

        assertThat(balance(creator)).isEqualByComparingTo("80000");
        assertThat(balance(joiner)).isEqualByComparingTo("20000");
    }

    @Test
    void secondGroupByTheSameCreatorIsRejected() throws Exception {
        Customer creator = register();
        create(creator, 1000);

        var second = doPost("/api/kameti", creator.token(), groupBody(1000));

        assertThat(second.status()).isEqualTo(409);
    }

    @Test
    void outsidersCannotSeeMembers() throws Exception {
        String group = create(register(), 1000);

        assertThat(doGet("/api/kameti/" + group, register().token()).status()).isEqualTo(403);
    }

    @Test
    void twoUsersRacingForTheLastSeatOnlyOneWins() throws Exception {
        String group = create(register(), 1000);
        Customer a = register();
        Customer b = register();
        Callable<Integer> joinA = () -> doPost("/api/kameti/" + group + "/join", a.token(), null).status();
        Callable<Integer> joinB = () -> doPost("/api/kameti/" + group + "/join", b.token(), null).status();

        var pool = Executors.newFixedThreadPool(2);
        try {
            var results = pool.invokeAll(List.of(joinA, joinB));

            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdown();
        }
    }

    private String create(Customer creator, int monthly) throws Exception {
        return doPost("/api/kameti", creator.token(), groupBody(monthly)).body().get("circleId").asText();
    }

    private static Map<String, Object> groupBody(int monthly) {
        return Map.of("name", "Integration group", "monthlyAmount", monthly, "totalMembers", 2);
    }
}
