package com.github.rafael_souza_de_almeida.ticket_mania.order.controller.docs;

import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderSummaryDto;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Orders", description = "Endpoints for creating, paying, and consulting ticket orders")
@SecurityRequirement(name = "bearerAuth")
public interface OrderControllerDocs {

    @Operation(
            summary = "Create a new order",
            description = "Reserves available tickets for the specified event and ticket type, creating a pending order for the authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Order created and tickets reserved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = OrderResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body or validation error", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Insufficient available tickets or high concurrency lock conflict", content = @Content)
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<OrderResponseDto> create(@Valid @RequestBody OrderRequestDto requestDto);

    @Operation(
            summary = "Simulate successful order payment",
            description = "Marks a pending order belonging to the authenticated user as COMPLETED, updates ticket statuses to SOLD, and publishes a confirmation event."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Order payment confirmed successfully", content = @Content),
            @ApiResponse(responseCode = "400", description = "Order is already completed or not in PENDING status", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - order does not belong to the authenticated user", content = @Content),
            @ApiResponse(responseCode = "404", description = "Order not found", content = @Content)
    })
    @PatchMapping("/mock-success/{orderId}")
    ResponseEntity<Void> simulateSuccessfulPayment(
            @Parameter(description = "Unique identifier of the order to fulfill", required = true)
            @PathVariable UUID orderId,
            @Parameter(hidden = true)
            @AuthenticationPrincipal User user
    );

    @Operation(
            summary = "List authenticated user's orders",
            description = "Retrieves a paginated list of all orders placed by the authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Orders retrieved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = OrderSummaryDto.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content)
    })
    @GetMapping(value = "/me", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Page<OrderSummaryDto>> findMyOrders(
            @Parameter(hidden = true)
            @AuthenticationPrincipal User user,
            @Parameter(description = "Page number (zero-based)", example = "0")
            @RequestParam(value = "page", defaultValue = "0") Integer page,
            @Parameter(description = "Number of items per page", example = "12")
            @RequestParam(value = "size", defaultValue = "12") Integer size,
            @Parameter(description = "Sort direction (asc or desc)", example = "asc")
            @RequestParam(value = "direction", defaultValue = "asc") String direction
    );

    @Operation(
            summary = "Get order details by ID",
            description = "Retrieves the summary and ticket list of a specific order belonging to the authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Order details retrieved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = OrderSummaryDto.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "404", description = "Order not found or does not belong to the authenticated user", content = @Content)
    })
    @GetMapping(value = "/{orderId}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<OrderSummaryDto> findOrder(
            @Parameter(hidden = true)
            @AuthenticationPrincipal User user,
            @Parameter(description = "Unique identifier of the order", required = true)
            @PathVariable UUID orderId
    );
}