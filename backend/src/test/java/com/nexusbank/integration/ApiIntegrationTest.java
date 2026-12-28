package com.nexusbank.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Starts the whole application and calls it over HTTP (MockMvc). Every test registers its own users. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiIntegrationTest {
    protected static final String DEMO_PASSWORD = "Nexus@2026!";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;

    protected record Response(int status, JsonNode body) {}

    protected record Customer(String token, String accountId, String accountNumber) {}

    protected Response send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        MvcResult result = mvc.perform(request).andReturn();
        String text = result.getResponse().getContentAsString();
        return new Response(result.getResponse().getStatus(), text.isBlank() ? json.nullNode() : json.readTree(text));
    }

    protected Response doGet(String path, String token) throws Exception {
        return send(get(path), token, null);
    }

    protected Response doPost(String path, String token, Object body) throws Exception {
        return send(post(path), token, body);
    }

    protected Customer register() throws Exception {
        String email = "it-" + UUID.randomUUID() + "@test.dev";
        Response created = doPost("/api/auth/register", null,
                Map.of("fullName", "Test Customer", "email", email, "password", "Test@12345"));
        String token = created.body().get("token").asText();
        JsonNode account = doGet("/api/accounts", token).body().get(0);
        return new Customer(token, account.get("accountId").asText(), account.get("accountNumber").asText());
    }

    protected String login(String email) throws Exception {
        return doPost("/api/auth/login", null, Map.of("email", email, "password", DEMO_PASSWORD))
                .body().get("token").asText();
    }

    protected BigDecimal balance(Customer customer) throws Exception {
        return doGet("/api/accounts", customer.token()).body().get(0).get("balance").decimalValue();
    }
}
