package foodrescuetn4das_i2.surprise.controllers;

import foodrescuetn4das_i2.surprise.dto.CollectRequest;
import foodrescuetn4das_i2.surprise.dto.OrderRequest;
import foodrescuetn4das_i2.surprise.dto.OrderResponse;
import foodrescuetn4das_i2.surprise.security.CurrentUser;
import foodrescuetn4das_i2.surprise.service.BasketOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/surprise-baskets/orders")
@Tag(name = "Basket orders", description = "Reserve, pay (simulated), collect and cancel basket orders")
public class BasketOrderController {

    private final BasketOrderService orderService;

    public BasketOrderController(BasketOrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Reserve baskets; returns the order with its pickup code")
    @ApiResponse(responseCode = "201", description = "Order reserved, stock decreased, pickup code generated")
    @ApiResponse(responseCode = "400", description = "Invalid body",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Basket not available or not enough stock",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request,
                                                Authentication authentication) {
        OrderResponse created = orderService.create(request, CurrentUser.of(authentication));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List orders (a citizen only gets their own)")
    @ApiResponse(responseCode = "200", description = "List of orders (may be empty)")
    public List<OrderResponse> findAll(@RequestParam(required = false) UUID buyerUserId,
                                       @RequestParam(required = false) UUID basketId,
                                       Authentication authentication) {
        return orderService.findAll(buyerUserId, basketId, CurrentUser.of(authentication));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one order")
    @ApiResponse(responseCode = "200", description = "Order found")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public OrderResponse findById(@PathVariable UUID id, Authentication authentication) {
        return orderService.findById(id, CurrentUser.of(authentication));
    }

    @PostMapping("/{id}/pay")
    @Operation(summary = "Simulate the payment of a reserved order")
    @ApiResponse(responseCode = "200", description = "Order paid")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Order is not RESERVED",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public OrderResponse pay(@PathVariable UUID id, Authentication authentication) {
        return orderService.pay(id, CurrentUser.of(authentication));
    }

    @PostMapping("/{id}/collect")
    @Operation(summary = "Hand the basket over after checking the pickup code")
    @ApiResponse(responseCode = "200", description = "Order collected")
    @ApiResponse(responseCode = "400", description = "Missing or wrong pickup code",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Order not paid yet, already collected, or code expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public OrderResponse collect(@PathVariable UUID id, @Valid @RequestBody CollectRequest request) {
        return orderService.collect(id, request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an order and give the stock back to the basket")
    @ApiResponse(responseCode = "200", description = "Order cancelled")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Order already collected or cancelled",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public OrderResponse cancel(@PathVariable UUID id, Authentication authentication) {
        return orderService.cancel(id, CurrentUser.of(authentication));
    }
}
