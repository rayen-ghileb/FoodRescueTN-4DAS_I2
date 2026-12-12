package foodrescuetn4das_i2.gateway;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR;

@Component
public class UpstreamConnectionFilter implements GlobalFilter, Ordered {
    private static final Logger LOG = LoggerFactory.getLogger(UpstreamConnectionFilter.class);
    @Override public int getOrder() { return 1; }
    @Override public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).onErrorResume(error -> {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConnectException || cause instanceof UnknownHostException) {
                    if (exchange.getResponse().isCommitted()) return Mono.error(error);
                    Route route = exchange.getAttribute(GATEWAY_ROUTE_ATTR);
                    URI target = exchange.getAttribute(GATEWAY_REQUEST_URL_ATTR);
                    LOG.warn("Upstream connection unavailable for route {} at {}:{} ({})",
                            route == null ? "unknown" : route.getId(),
                            target == null ? "unknown" : target.getHost(),
                            target == null ? -1 : target.getPort(), cause.getClass().getSimpleName());
                    exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                    return exchange.getResponse().setComplete();
                }
            }
            return Mono.error(error);
        });
    }
}
