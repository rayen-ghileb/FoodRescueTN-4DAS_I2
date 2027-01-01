package foodrescuetn4das_i2.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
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
        properties = {"eureka.client.enabled=false", "foodrescue.docs.user.path=/user-docs"})
@Import(TestTokens.class)
class GatewayRoutingTests {
    private static final HttpServer backend;
    private static final int stoppedPort;
    static {
        try {
            backend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            backend.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                byte[] bytes = exchange.getRequestBody().readAllBytes();
                int status = 422;
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("X-Seen-Method", exchange.getRequestMethod());
                exchange.getResponseHeaders().set("X-Seen-Path", path);
                exchange.getResponseHeaders().set("X-Seen-Query", String.valueOf(exchange.getRequestURI().getRawQuery()));
                exchange.getResponseHeaders().set("X-Seen-Actor", String.valueOf(exchange.getRequestHeaders().getFirst("X-Actor-Id")));
                exchange.getResponseHeaders().set("X-Seen-Auth", String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
                if (path.endsWith("/v3/api-docs")) {
                    status = 200;
                    bytes = """
                        {"openapi":"3.0.1","info":{"title":"Fixture","version":"1"},
                         "servers":[{"url":"http://backend:8082"}],
                         "components":{"securitySchemes":{"bearer":{"type":"http","scheme":"bearer"}}},
                         "security":[{"bearer":[]}],
                         "paths":{"/api/pickups":{"servers":[{"url":"http://wrong"}],
                           "get":{"servers":[{"url":"http://wrong"}],"security":[{"bearer":[]}],"responses":{}}},
                           "/api/local/candidates":{"get":{"responses":{}}},"/hello":{"get":{"responses":{}}}}}
                        """.getBytes(StandardCharsets.UTF_8);
                } else if (path.equals("/user-docs")) {
                    status = 401;
                    exchange.getResponseHeaders().set("Content-Type", "text/plain");
                    exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                    bytes = "Authentication required".getBytes(StandardCharsets.UTF_8);
                } else if (bytes.length == 0) { bytes = "[]".getBytes(StandardCharsets.UTF_8); }
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            backend.start();
            HttpServer stopped = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stoppedPort = stopped.getAddress().getPort(); stopped.start(); stopped.stop(0);
        } catch (Exception error) { throw new ExceptionInInitializerError(error); }
    }
    @DynamicPropertySource static void instances(DynamicPropertyRegistry properties) {
        for (String service : new String[]{"MATCHING-PICKUP-SERVICE", "PARTNER-SERVICE", "SURPRISE", "USER-SERVICE"}) {
            properties.add("spring.cloud.discovery.client.simple.instances." + service + "[0].uri",
                    () -> "http://127.0.0.1:" + backend.getAddress().getPort());
        }
        properties.add("spring.cloud.discovery.client.simple.instances.VOLUNTEER[0].uri", () -> "http://127.0.0.1:" + stoppedPort);
    }
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private URI uri(String path) { return URI.create("http://127.0.0.1:" + port + path); }
    private HttpResponse<String> get(String path) throws Exception { return get(path, "test-only"); }
    private HttpResponse<String> get(String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(uri(path)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
    @AfterAll static void close() { backend.stop(0); }

    @Test void forwardsMethodsBodiesHeadersQueriesAndStatus() throws Exception {
        for (String method : new String[]{"GET", "POST", "PUT", "PATCH", "DELETE"}) {
            String body = "{\"status\":\"IN_TRANSIT\"}";
            var response = client.send(HttpRequest.newBuilder(uri("/api/pickups/id/status?driverId=abc&note=a%20b"))
                    .method(method, HttpRequest.BodyPublishers.ofString(body)).header("Content-Type", "application/json")
                    .header("X-Actor-Id", "audit-test").header("Authorization", "Bearer test-only").build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(422, response.statusCode()); assertEquals(body, response.body());
            assertEquals(method, response.headers().firstValue("X-Seen-Method").orElseThrow());
            assertEquals("driverId=abc&note=a%20b", response.headers().firstValue("X-Seen-Query").orElseThrow());
            assertEquals("audit-test", response.headers().firstValue("X-Seen-Actor").orElseThrow());
            assertEquals("Bearer test-only", response.headers().firstValue("X-Seen-Auth").orElseThrow());
        }
    }
    @Test void routesRootsAndPartnerAliasWithoutCollision() throws Exception {
        for (String path : new String[]{"/api/matching/hello", "/api/matches", "/api/pickups", "/api/assignments/id/cancel", "/api/partners", "/api/users", "/users/hello", "/api/surprise-baskets/orders"}) {
            assertEquals(422, get(path).statusCode(), path);
        }
        var alias = get("/api/partner/hello"); assertEquals(422, alias.statusCode());
        assertEquals("/hello", alias.headers().firstValue("X-Seen-Path").orElseThrow());
        assertEquals(404, get("/hello").statusCode());
    }
    @Test void missingAndStoppedServicesReturn503() throws Exception {
        for (String path : new String[]{"/api/offers", "/api/reservations/id", "/api/impact/hello", "/volunteer/hello", "/docs/donation"}) {
            assertEquals(503, get(path).statusCode(), path);
        }
    }
    @Test void internalEndpointsAreExcluded() throws Exception {
        for (String path : new String[]{"/api/local/candidates", "/actuator/env", "/actuator/gateway/routes", "/MATCHING-PICKUP-SERVICE/actuator/health"}) {
            assertEquals(404, get(path).statusCode(), path);
        }
    }
    @Test void corsAllowsAngularAndRejectsOtherOrigins() throws Exception {
        var response = client.send(HttpRequest.newBuilder(uri("/api/pickups")).method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:4200").header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "authorization,content-type,x-actor-id").build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("http://localhost:4200", response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
        var forbidden = client.send(HttpRequest.newBuilder(uri("/api/pickups")).GET().header("Origin", "https://untrusted.example").build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbidden.statusCode());
    }
    @Test void swaggerUsesGatewayAndRetainsSecurity() throws Exception {
        var response = get("/docs/matching"); assertEquals(200, response.statusCode());
        var doc = JsonMapper.builder().build().readTree(response.body());
        assertEquals("/", doc.at("/servers/0/url").asText());
        assertEquals("/", doc.at("/paths/~1api~1pickups/servers/0/url").asText());
        assertEquals("/", doc.at("/paths/~1api~1pickups/get/servers/0/url").asText());
        assertFalse(doc.get("paths").has("/api/local/candidates"));
        assertEquals("bearer", doc.at("/components/securitySchemes/bearer/scheme").asText());
        assertTrue(doc.at("/security/0").has("bearer")); assertTrue(doc.at("/paths/~1api~1pickups/get/security/0").has("bearer"));
        var partner = JsonMapper.builder().build().readTree(get("/docs/partner").body());
        assertTrue(partner.get("paths").has("/api/partner/hello")); assertFalse(partner.get("paths").has("/hello"));
        assertEquals("/api/surprise-baskets/v3/api-docs", get("/docs/surprise").headers().firstValue("X-Seen-Path").orElseThrow());
    }
    @Test void businessRoutesNeedAValidToken() throws Exception {
        for (String token : new String[]{null, "expired"}) {
            var response = get("/api/partners", token);
            assertEquals(401, response.statusCode());
            assertTrue(response.headers().firstValue("WWW-Authenticate").orElseThrow().startsWith("Bearer"));
        }
        assertEquals(422, get("/api/partners", "test-only").statusCode(), "reaches the service");
    }
    @Test void adminRoutesNeedTheAdminRole() throws Exception {
        assertEquals(403, get("/api/admin/drivers", "test-only").statusCode());
        assertEquals(503, get("/api/admin/drivers", "admin").statusCode(), "allowed, but the test service is stopped");
    }
    @Test void documentationAndHelloStayPublic() throws Exception {
        for (String path : new String[]{"/docs/matching", "/swagger-ui.html", "/actuator/health"}) {
            assertNotEquals(401, get(path, null).statusCode(), path);
        }
        assertEquals(422, get("/api/matching/hello", null).statusCode(), "reaches the service");
    }
    @Test void a401CarriesTheCorsHeaders() throws Exception {
        var response = client.send(HttpRequest.newBuilder(uri("/api/pickups")).GET().header("Origin", "http://localhost:4200").build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode());
        assertEquals("http://localhost:4200", response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
    }
    @Test void protectedDocumentationRemainsProtected() throws Exception {
        var response = get("/docs/user"); assertEquals(401, response.statusCode());
        assertEquals("Authentication required", response.body());
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElseThrow());
    }
    @Test void metricsAndSwaggerConfigStayAvailable() throws Exception {
        assertEquals(200, get("/actuator/health").statusCode());
        assertTrue(get("/actuator/prometheus").body().contains("jvm_memory_used_bytes"));
        var config = JsonMapper.builder().build().readTree(get("/v3/api-docs/swagger-config").body());
        assertEquals(7, config.get("urls").size());
    }
}
