package foodrescuetn4das_i2.surprise;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Full business scenario over HTTP against the PostgreSQL test database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
class SurpriseFlowIT {

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void publishOrderPayCollectScenario() throws Exception {
        HttpResponse<String> created = send("POST", "/api/surprise-baskets", """
                {"offerId":"%s","name":"Evening bakery basket","price":7.50,"quantityAvailable":5,"governorate":"Tunis"}
                """.formatted(UUID.randomUUID()));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.headers().firstValue("location")).isPresent();
        String basketId = json.readTree(created.body()).get("id").asText();

        assertThat(send("POST", "/api/surprise-baskets/" + basketId + "/descriptions",
                "{\"category\":\"BAKERY\",\"description\":\"Croissants\",\"allergenInfo\":\"Gluten\"}")
                .statusCode()).isEqualTo(201);

        HttpResponse<String> ordered = send("POST", "/api/surprise-baskets/orders",
                "{\"basketId\":\"%s\",\"buyerUserId\":\"%s\",\"quantity\":2}".formatted(basketId, UUID.randomUUID()));
        assertThat(ordered.statusCode()).isEqualTo(201);
        JsonNode order = json.readTree(ordered.body());
        String orderId = order.get("id").asText();
        assertThat(order.get("totalPrice").decimalValue()).isEqualByComparingTo("15.00");
        assertThat(order.get("status").asText()).isEqualTo("RESERVED");

        JsonNode basket = json.readTree(send("GET", "/api/surprise-baskets/" + basketId, null).body());
        assertThat(basket.get("quantityAvailable").asInt()).isEqualTo(3);

        HttpResponse<String> oversell = send("POST", "/api/surprise-baskets/orders",
                "{\"basketId\":\"%s\",\"buyerUserId\":\"%s\",\"quantity\":4}".formatted(basketId, UUID.randomUUID()));
        assertThat(oversell.statusCode()).isEqualTo(409);
        assertThat(oversell.headers().firstValue("content-type").orElseThrow()).startsWith("application/problem+json");

        assertThat(send("POST", "/api/surprise-baskets/orders/" + orderId + "/collect",
                "{\"code\":\"" + order.get("pickupCode").asText() + "\"}").statusCode())
                .as("cannot collect before paying").isEqualTo(409);
        assertThat(send("POST", "/api/surprise-baskets/orders/" + orderId + "/pay", null).statusCode()).isEqualTo(200);
        assertThat(send("POST", "/api/surprise-baskets/orders/" + orderId + "/collect", "{\"code\":\"WRONG000\"}")
                .statusCode()).isEqualTo(400);

        HttpResponse<String> collected = send("POST", "/api/surprise-baskets/orders/" + orderId + "/collect",
                "{\"code\":\"" + order.get("pickupCode").asText() + "\"}");
        assertThat(collected.statusCode()).isEqualTo(200);
        assertThat(json.readTree(collected.body()).get("status").asText()).isEqualTo("COLLECTED");

        assertThat(send("DELETE", "/api/surprise-baskets/" + basketId, null).statusCode())
                .as("an ordered basket is kept for history").isEqualTo(409);
        assertThat(send("GET", "/api/surprise-baskets?governorate=tunis", null).body()).contains(basketId);
    }

    @Test
    void basketCrudAndValidation() throws Exception {
        HttpResponse<String> invalid = send("POST", "/api/surprise-baskets",
                "{\"name\":\"\",\"price\":-1,\"quantityAvailable\":5}");
        assertThat(invalid.statusCode()).isEqualTo(400);
        JsonNode errors = json.readTree(invalid.body()).get("errors");
        assertThat(errors.has("offerId")).isTrue();
        assertThat(errors.has("name")).isTrue();
        assertThat(errors.has("price")).isTrue();

        String body = "{\"offerId\":\"%s\",\"name\":\"Fruit basket\",\"price\":4.00,\"quantityAvailable\":%d}";
        UUID offerId = UUID.randomUUID();
        String id = json.readTree(send("POST", "/api/surprise-baskets", body.formatted(offerId, 2)).body())
                .get("id").asText();

        HttpResponse<String> updated = send("PUT", "/api/surprise-baskets/" + id, body.formatted(offerId, 0));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(json.readTree(updated.body()).get("status").asText()).isEqualTo("SOLD_OUT");

        assertThat(send("DELETE", "/api/surprise-baskets/" + id, null).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/api/surprise-baskets/" + id, null).statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
