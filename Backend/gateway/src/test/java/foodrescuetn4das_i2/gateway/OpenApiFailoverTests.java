package foodrescuetn4das_i2.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@Import(TestTokens.class)
class OpenApiFailoverTests {
    private static final Map<String, String> SERVICES = Map.of(
            "matching", "MATCHING-PICKUP-SERVICE", "donation", "DONATION-OFFER-SERVICE",
            "partner", "PARTNER-SERVICE", "impact", "IMPACT", "volunteer", "VOLUNTEER",
            "surprise", "SURPRISE", "user", "USER-SERVICE");
    private static final AtomicInteger status = new AtomicInteger(200);
    private static final AtomicInteger received = new AtomicInteger();
    private static final HttpServer backend;
    private static final int stoppedPort;
    static {
        try {
            backend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            backend.createContext("/", exchange -> {
                received.incrementAndGet();
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("X-Seen-Path", exchange.getRequestURI().getPath());
                exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                byte[] body = """
                    {"openapi":"3.1.0","info":{"title":"Live fixture","version":"1"},
                     "servers":[{"url":"http://backend:8081"}],
                     "paths":{"/users/hello":{"get":{"responses":{"200":{"description":"OK"}}}}},
                     "components":{"securitySchemes":{"bearer":{"type":"http","scheme":"bearer"}}},
                     "security":[{"bearer":[]}]}
                    """.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status.get(), body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            backend.start();
            HttpServer stopped = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stoppedPort = stopped.getAddress().getPort();
            stopped.start(); stopped.stop(0);
        } catch (Exception error) { throw new ExceptionInInitializerError(error); }
    }
    @DynamicPropertySource static void instances(DynamicPropertyRegistry properties) {
        for (String serviceId : SERVICES.values()) {
            String key = "spring.cloud.discovery.client.simple.instances." + serviceId;
            properties.add(key + "[0].uri", () -> "http://127.0.0.1:" + stoppedPort);
            properties.add(key + "[1].uri", () -> "http://127.0.0.1:" + backend.getAddress().getPort());
        }
    }
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private HttpResponse<String> request(String path, String method) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Authorization", "Bearer test-only")
                .method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }
    @AfterAll static void close() { backend.stop(0); }

    @Test void allSevenDocumentsRecoverFromAStaleInstance() throws Exception {
        status.set(200);
        for (String service : SERVICES.keySet()) {
            // Repeated requests must pass regardless of Round Robin's initial index.
            for (int i = 0; i < 4; i++) {
                var response = request("/docs/" + service, "GET");
                assertEquals(200, response.statusCode(), service);
                String path = service.equals("surprise") ? "/api/surprise-baskets/v3/api-docs" : "/v3/api-docs";
                assertEquals(path, response.headers().firstValue("X-Seen-Path").orElseThrow());
                var document = JsonMapper.builder().build().readTree(response.body());
                assertEquals("3.1.0", document.get("openapi").asText());
                assertEquals("/", document.at("/servers/0/url").asText());
                assertEquals("bearer", document.at("/components/securitySchemes/bearer/scheme").asText());
                assertTrue(document.at("/security/0").has("bearer"));
            }
        }
    }

    @Test void backendHttpErrorsArePreservedWithoutRetry() throws Exception {
        try {
            for (int code : new int[]{401, 403, 404, 500, 503}) {
                status.set(code);
                for (int i = 0; i < 2; i++) {
                    int before = received.get();
                    var response = request("/docs/user", "GET");
                    assertEquals(code, response.statusCode());
                    assertEquals(1, received.get() - before, "Do not repeat a backend HTTP error");
                    assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElseThrow());
                }
            }
        } finally { status.set(200); }
    }

    @Test void businessWritesAreNotRetried() throws Exception {
        status.set(200);
        int successes = 0, unavailable = 0;
        for (int i = 0; i < 4; i++) {
            int code = request("/api/users", "POST").statusCode();
            if (code == 200) successes++;
            else if (code == 503) unavailable++;
            else fail("Unexpected status " + code);
        }
        assertEquals(2, successes);
        assertEquals(2, unavailable, "A write to the unavailable instance must not be retried");
    }
}
