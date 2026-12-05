package com.github.rafael_souza_de_almeida.ticket_mania.catalog.controller;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.controller.docs.EventControllerDocs;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.service.EventService;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketBatchRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.service.TicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
public class EventController implements EventControllerDocs {

    private final EventService eventService;
    private final TicketService ticketService;

    public EventController(EventService eventService, TicketService ticketService) {
        this.eventService = eventService;
        this.ticketService = ticketService;
    }

    @GetMapping
    @Override
    public ResponseEntity<Page<EventResponseDto>> findAll(
            @RequestParam(value = "page", defaultValue = "0") Integer page,
            @RequestParam(value = "size", defaultValue = "12") Integer size,
            @RequestParam(value = "direction", defaultValue = "asc") String direction
    ) {

        var sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;

        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, "name"));

        return ResponseEntity.ok(eventService.findAll(pageable));
    }

    @GetMapping("/search/{name}")
    @Override
    public ResponseEntity<Page<EventResponseDto>> findByName(@PathVariable String name,
                                                             @RequestParam(value = "page", defaultValue = "0") Integer page,
                                                             @RequestParam(value = "size", defaultValue = "12") Integer size,
                                                             @RequestParam(value = "direction", defaultValue = "asc") String direction) {

        var sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;

        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, "name"));

        return ResponseEntity.ok(eventService.findByName(name, pageable));



    }

    @PostMapping
    @Override
    public ResponseEntity<EventResponseDto> create(@RequestBody @Valid EventRequestDto requestDto) {

        EventResponseDto response = eventService.create(requestDto);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);

    }

    @PutMapping("/{id}")
    @Override
    public ResponseEntity<EventResponseDto> update(@PathVariable UUID id, @RequestBody @Valid EventRequestDto requestDto) {

        EventResponseDto response = eventService.update(requestDto, id);

        return ResponseEntity.status(HttpStatus.OK).body(response);

    }

    @DeleteMapping("/{id}")
    @Override
    public void delete(@PathVariable UUID id) {

        eventService.delete(id);

    }

    @PostMapping("/{id}/tickets")
    @Override
    public ResponseEntity<Void> add_tickets(@PathVariable UUID id, @RequestBody @Valid TicketBatchRequestDto dto) {

        ticketService.generateTicketsForEvent(id, dto);

        return ResponseEntity.status(HttpStatus.OK).build();

    }

    @PutMapping("/{eventId}/tickets/{type}")
    @Override
    public TicketUpdateResponseDto updateTicketPrice(@PathVariable UUID eventId,
                                                     @PathVariable TicketType type,
                                                     @RequestBody @Valid TicketUpdateRequestDto dto) {
        return ticketService.updatePrice(eventId, type, dto);
    }

    @DeleteMapping("/{eventId}/tickets/{type}")
    @Override
    public TicketUpdateResponseDto deleteTickets(@PathVariable UUID eventId,
                                                 @PathVariable TicketType type,
                                                 @RequestParam(required = false) @Min(1) Integer quantity) {
        return ticketService.deleteAvailable(eventId, type, quantity);
    }



}
