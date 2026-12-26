package com.julnow.listing.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.julnow.listing.common.ApiException;
import com.sun.net.httpserver.HttpServer;

// A small local HTTP server plays auth-service
class AuthClientTest {

    private static final String SECRET = "test-only-internal-secret-0123456789";
    private static final String PATH = "/internal/owners/12/plan";

    private static final String PLAN = """
            { "ownerId": 12, "planCode": "STARTER", "status": "ACTIVE", "endsAt": "2027-02-04T08:30:00Z",
              "listingLimit": 5 }""";

    private HttpServer server;
    private volatile String sentSecret;
    private AuthClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        client = new AuthClient("http://localhost:" + server.getAddress().getPort(), SECRET);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void readsThePlanWithTheSecret() {
        answer(200, PLAN);

        OwnerPlan plan = client.getPlan(12L);

        assertEquals(SECRET, sentSecret);
        assertEquals("ACTIVE", plan.status());
        assertEquals(5, plan.listingLimit());
    }

    @Test
    void ownerWithoutASubscriptionHasLimit0() {
        answer(200, "{ \"ownerId\": 12, \"planCode\": null, \"status\": null, \"endsAt\": null, \"listingLimit\": 0 }");

        assertEquals(0, client.getPlan(12L).listingLimit());
    }

    @Test
    void errorAnswersAre503() {
        for (int status : new int[] {403, 404, 500}) {
            answer(status, "{ \"code\": \"FORBIDDEN\", \"detail\": \"No\" }");
            assertUnavailable();
            server.removeContext(PATH);
        }
    }

    @Test
    void brokenAnswersAre503() {
        for (String body : new String[] {"", "null", "not json", "{}",
                PLAN.replace("\"listingLimit\": 5", "\"listingLimit\": null"),
                PLAN.replace("\"listingLimit\": 5", "\"listingLimit\": -1"),
                PLAN.replace("\"listingLimit\": 5", "\"listingLimit\": \"many\""),
                PLAN.replace("\"ownerId\": 12", "\"ownerId\": 13")}) {
            answer(200, body);
            assertUnavailable();
            server.removeContext(PATH);
        }
    }

    // The read timeout is 5 seconds
    @Test
    void slowAnswerIs503() {
        server.createContext(PATH, exchange -> {
            try {
                Thread.sleep(6000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertUnavailable();
    }

    @Test
    void stoppedServiceIs503() {
        server.stop(0);

        assertUnavailable();
    }

    private void assertUnavailable() {
        ApiException e = assertThrows(ApiException.class, () -> client.getPlan(12L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        assertEquals("AUTH_SERVICE_UNAVAILABLE", e.getCode());
    }

    private void answer(int status, String json) {
        server.createContext(PATH, exchange -> {
            sentSecret = exchange.getRequestHeaders().getFirst("X-Internal-Secret");
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }
}
