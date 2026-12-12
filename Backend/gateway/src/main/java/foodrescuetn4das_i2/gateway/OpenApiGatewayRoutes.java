package foodrescuetn4das_i2.gateway;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.filter.factory.RetryGatewayFilterFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.json.JsonMapper;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods = false)
public class OpenApiGatewayRoutes {
    private static final JsonMapper JSON = new JsonMapper();
    @Bean
    RouteLocator downstreamOpenApiRoutes(RouteLocatorBuilder builder, Environment env,
                                         RetryGatewayFilterFactory retryFactory) {
        RouteLocatorBuilder.Builder routes = builder.routes();
        for (String service : List.of("matching", "donation", "partner", "impact",
                "volunteer", "surprise", "user")) {
            String key = "foodrescue.docs." + service;
            String serviceId = env.getRequiredProperty(key + ".service-id");
            String docsPath = env.getRequiredProperty(key + ".path");
            routes.route(service + "-openapi", r -> r.path("/docs/" + service)
                    .and().method("GET")
                    .filters(f -> f.setPath(docsPath)
                            .removeRequestHeader("Accept-Encoding")
                            // An expired UP lease can still be cached. Retry only this
                            // read-only document lookup once, selecting the next instance.
                            // Do not retry backend HTTP errors (including 401/403/5xx).
                            // Order 2 runs inside UpstreamConnectionFilter (order 1),
                            // before it converts an exhausted connection error to 503.
                            .filter(retryFactory.apply(new RetryGatewayFilterFactory.RetryConfig()
                                    .setRetries(1).setMethods(HttpMethod.GET)
                                    .setSeries().setStatuses()
                                    .setExceptions(ConnectException.class, UnknownHostException.class)), 2)
                            .modifyResponseBody(String.class, String.class, (exchange, body) -> {
                                if (body == null || !exchange.getResponse().getStatusCode().is2xxSuccessful()) {
                                    return Mono.justOrEmpty(body);
                                }
                                try {
                                    Map document = JSON.readValue(body, Map.class);
                                    return Mono.just(JSON.writeValueAsString(useGatewayServer(service, document)));
                                } catch (RuntimeException invalidJson) {
                                    return Mono.just(body);
                                }
                            }))
                    .uri("lb://" + serviceId));
        }
        return routes.build();
    }

    // Keep API paths intact, but use the gateway origin for Swagger Try it out.
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Map useGatewayServer(String service, Map body) {
        if (body == null || !body.containsKey("openapi")) return body;
        Map result = new LinkedHashMap(body);
        List<Map<String, String>> servers = List.of(Map.of("url", "/", "description", "FoodRescue API Gateway"));
        result.put("servers", servers);
        if (result.get("paths") instanceof Map paths) {
            if ("matching".equals(service)) {
                paths.keySet().removeIf(key -> key.toString().equals("/api/local") || key.toString().startsWith("/api/local/"));
            }
            if ("partner".equals(service) && paths.containsKey("/hello")) {
                paths.put("/api/partner/hello", paths.remove("/hello"));
            }
            for (Object item : paths.values()) {
                if (!(item instanceof Map path)) continue;
                if (path.containsKey("servers")) path.put("servers", servers);
                for (String method : List.of("get", "put", "post", "delete", "options", "head", "patch", "trace")) {
                    if (path.get(method) instanceof Map operation && operation.containsKey("servers")) {
                        operation.put("servers", servers);
                    }
                }
            }
        }
        return result;
    }
}
