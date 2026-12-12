package foodrescuetn4das_i2.surprise.controllers;

import foodrescuetn4das_i2.surprise.dto.BasketRequest;
import foodrescuetn4das_i2.surprise.dto.BasketResponse;
import foodrescuetn4das_i2.surprise.dto.DescriptionRequest;
import foodrescuetn4das_i2.surprise.dto.DescriptionResponse;
import foodrescuetn4das_i2.surprise.entity.BasketStatus;
import foodrescuetn4das_i2.surprise.service.SurpriseBasketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/surprise-baskets")
@Tag(name = "Surprise baskets", description = "Publish, browse, update and remove discounted surplus-food baskets")
public class SurpriseBasketController {

    private final SurpriseBasketService basketService;

    public SurpriseBasketController(SurpriseBasketService basketService) {
        this.basketService = basketService;
    }

    @GetMapping(value = "/hello", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Health-style greeting used to check the route")
    @SecurityRequirements
    public String hello() {
        return "hello im surprise busket";
    }

    @PostMapping
    @Operation(summary = "Publish a new basket")
    @ApiResponse(responseCode = "201", description = "Basket created; Location header points to it")
    @ApiResponse(responseCode = "400", description = "Invalid body",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<BasketResponse> create(@Valid @RequestBody BasketRequest request) {
        BasketResponse created = basketService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List baskets, optionally filtered by governorate and/or status")
    @ApiResponse(responseCode = "200", description = "List of baskets (may be empty)")
    public List<BasketResponse> findAll(@RequestParam(required = false) String governorate,
                                        @RequestParam(required = false) BasketStatus status) {
        return basketService.findAll(governorate, status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one basket")
    @ApiResponse(responseCode = "200", description = "Basket found")
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BasketResponse findById(@PathVariable UUID id) {
        return basketService.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a basket (price, stock, name...)")
    @ApiResponse(responseCode = "200", description = "Basket updated")
    @ApiResponse(responseCode = "400", description = "Invalid body",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Basket is cancelled",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BasketResponse update(@PathVariable UUID id, @Valid @RequestBody BasketRequest request) {
        return basketService.update(id, request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Withdraw a basket from sale")
    @ApiResponse(responseCode = "200", description = "Basket cancelled")
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Basket still has reserved or paid orders",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BasketResponse cancel(@PathVariable UUID id) {
        return basketService.cancel(id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a basket that was never ordered")
    @ApiResponse(responseCode = "204", description = "Basket deleted")
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Basket already has orders; cancel it instead",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        basketService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/descriptions")
    @Operation(summary = "Add a content line (category, description, allergens) to a basket")
    @ApiResponse(responseCode = "201", description = "Description added")
    @ApiResponse(responseCode = "400", description = "Invalid body",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<DescriptionResponse> addDescription(@PathVariable UUID id,
                                                              @Valid @RequestBody DescriptionRequest request) {
        DescriptionResponse created = basketService.addDescription(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{descriptionId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}/descriptions")
    @Operation(summary = "List the content lines of a basket")
    @ApiResponse(responseCode = "200", description = "Descriptions of the basket")
    @ApiResponse(responseCode = "404", description = "Basket not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<DescriptionResponse> findDescriptions(@PathVariable UUID id) {
        return basketService.findDescriptions(id);
    }

    @DeleteMapping("/{id}/descriptions/{descriptionId}")
    @Operation(summary = "Remove a content line from a basket")
    @ApiResponse(responseCode = "204", description = "Description removed")
    @ApiResponse(responseCode = "404", description = "Description not found in this basket",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> deleteDescription(@PathVariable UUID id, @PathVariable UUID descriptionId) {
        basketService.deleteDescription(id, descriptionId);
        return ResponseEntity.noContent().build();
    }
}
