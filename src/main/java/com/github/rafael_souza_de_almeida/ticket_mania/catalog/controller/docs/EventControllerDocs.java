package com.github.rafael_souza_de_almeida.ticket_mania.catalog.controller.docs;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketBatchRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Events", description = "Endpoints for managing events and their ticket inventory")
public interface EventControllerDocs {

    @Operation(
            summary = "List all events",
            description = "Retrieves a paginated list of all registered events."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Events retrieved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = EventResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Page<EventResponseDto>> findAll(
            @Parameter(description = "Page number (zero-based)", example = "0")
            @RequestParam(value = "page", defaultValue = "0") Integer page,
            @Parameter(description = "Number of items per page", example = "12")
            @RequestParam(value = "size", defaultValue = "12") Integer size,
            @Parameter(description = "Sort direction (asc or desc)", example = "asc")
            @RequestParam(value = "direction", defaultValue = "asc") String direction
    );

    @Operation(
            summary = "Search events by name",
            description = "Retrieves a paginated list of events matching the given name."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Matching events retrieved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = EventResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
    })
    @GetMapping(value = "/search/{name}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Page<EventResponseDto>> findByName(
            @Parameter(description = "Event name or partial search term", example = "Rock in Rio")
            @PathVariable String name,
            @Parameter(description = "Page number (zero-based)", example = "0")
            @RequestParam(value = "page", defaultValue = "0") Integer page,
            @Parameter(description = "Number of items per page", example = "12")
            @RequestParam(value = "size", defaultValue = "12") Integer size,
            @Parameter(description = "Sort direction (asc or desc)", example = "asc")
            @RequestParam(value = "direction", defaultValue = "asc") String direction
    );

    @Operation(
            summary = "Create a new event",
            description = "Creates a new event in the catalog. Requires ADMIN privileges.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Event created successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = EventResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body or validation error", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content)
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<EventResponseDto> create(@RequestBody @Valid EventRequestDto requestDto);

    @Operation(
            summary = "Update an existing event",
            description = "Updates event details by its unique identifier. Requires ADMIN privileges.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Event updated successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = EventResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body or validation error", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content)
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<EventResponseDto> update(
            @Parameter(description = "Unique identifier of the event", required = true)
            @PathVariable UUID id,
            @RequestBody @Valid EventRequestDto requestDto
    );

    @Operation(
            summary = "Delete an event",
            description = "Deletes an event by its unique identifier. Requires ADMIN privileges.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Event deleted successfully", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content)
    })
    @DeleteMapping("/{id}")
    void delete(
            @Parameter(description = "Unique identifier of the event", required = true)
            @PathVariable UUID id
    );

    @Operation(
            summary = "Add tickets in batch to an event",
            description = "Generates and adds a batch of tickets of a specific type and price to an event.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Tickets batch added successfully", content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid ticket batch payload", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content)
    })
    @PostMapping(value = "/{id}/tickets", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> add_tickets(
            @Parameter(description = "Unique identifier of the event", required = true)
            @PathVariable UUID id,
            @RequestBody @Valid TicketBatchRequestDto dto
    );

    @Operation(
            summary = "Update price of available tickets",
            description = "Updates the price of all AVAILABLE tickets of a given type for an event.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Available ticket prices updated successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = TicketUpdateResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Invalid price value or ticket type", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content)
    })
    @PutMapping(value = "/{eventId}/tickets/{type}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    TicketUpdateResponseDto updateTicketPrice(
            @Parameter(description = "Unique identifier of the event", required = true)
            @PathVariable UUID eventId,
            @Parameter(description = "Ticket category/type", required = true)
            @PathVariable TicketType type,
            @RequestBody @Valid TicketUpdateRequestDto dto
    );

    @Operation(
            summary = "Remove available tickets",
            description = "Deletes a specified quantity of AVAILABLE tickets of a given type from an event.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Available tickets deleted successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = TicketUpdateResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Invalid quantity or ticket type", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "Event not found", content = @Content)
    })
    @DeleteMapping(value = "/{eventId}/tickets/{type}", produces = MediaType.APPLICATION_JSON_VALUE)
    TicketUpdateResponseDto deleteTickets(
            @Parameter(description = "Unique identifier of the event", required = true)
            @PathVariable UUID eventId,
            @Parameter(description = "Ticket category/type", required = true)
            @PathVariable TicketType type,
            @Parameter(description = "Number of available tickets to remove (minimum 1)", example = "5")
            @RequestParam(required = false) @Min(1) Integer quantity
    );
}