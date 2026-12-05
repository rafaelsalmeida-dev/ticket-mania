package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.domain.Event;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.repository.EventRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketBatchRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.ticket.TicketUpdateResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.EventNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private EventRepository eventRepository;

    @InjectMocks
    private TicketService ticketService;

    @Captor
    private ArgumentCaptor<List<Ticket>> ticketsCaptor;

    private UUID eventId;
    private Event event;

    @BeforeEach
    void setUp() {
        eventId = UUID.randomUUID();
        event = new Event(eventId, "Show da Virada", LocalDateTime.now().plusMonths(3), "Copacabana", 100000);
    }

    @Test
    @DisplayName("generateTicketsForEvent - should generate the requested quantity of AVAILABLE tickets")
    void shouldGenerateRequestedQuantityOfTickets() {
        TicketBatchRequestDto dto = new TicketBatchRequestDto(5, TicketType.VIP, new BigDecimal("250.00"));

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        ticketService.generateTicketsForEvent(eventId, dto);

        verify(ticketRepository, times(1)).saveAll(ticketsCaptor.capture());

        List<Ticket> savedTickets = ticketsCaptor.getValue();
        assertEquals(5, savedTickets.size());

        for (Ticket ticket : savedTickets) {
            assertSame(event, ticket.getEvent());
            assertEquals(TicketType.VIP, ticket.getTicketType());
            assertEquals(TicketStatus.AVAILABLE, ticket.getStatus());
            assertEquals(new BigDecimal("250.00"), ticket.getPrice());
        }
    }

    @Test
    @DisplayName("generateTicketsForEvent - should throw EventNotFoundException when event does not exist")
    void shouldThrowWhenEventNotFound() {
        TicketBatchRequestDto dto = new TicketBatchRequestDto(5, TicketType.VIP, new BigDecimal("250.00"));

        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        assertThrows(EventNotFoundException.class, () -> ticketService.generateTicketsForEvent(eventId, dto));

        verify(ticketRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("generateTicketsForEvent - should persist an empty batch when requested quantity is zero")
    void shouldPersistEmptyBatchWhenQuantityIsZero() {
        TicketBatchRequestDto dto = new TicketBatchRequestDto(0, TicketType.VIP, new BigDecimal("250.00"));

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        ticketService.generateTicketsForEvent(eventId, dto);

        verify(ticketRepository, times(1)).saveAll(ticketsCaptor.capture());
        assertEquals(0, ticketsCaptor.getValue().size());
    }

    @Test
    @DisplayName("updatePrice - should update the price of the AVAILABLE tickets and report the counts")
    void shouldUpdatePriceOfAvailableTickets() {
        BigDecimal newPrice = new BigDecimal("300.00");

        when(eventRepository.existsById(eventId)).thenReturn(true);
        when(ticketRepository.updatePriceOfAvailable(eventId, "VIP", newPrice)).thenReturn(4);
        when(ticketRepository.countByEventIdAndTicketTypeAndStatus(eventId, TicketType.VIP, TicketStatus.AVAILABLE))
                .thenReturn(4L);

        TicketUpdateResponseDto response =
                ticketService.updatePrice(eventId, TicketType.VIP, new TicketUpdateRequestDto(newPrice));

        assertEquals(4, response.affected());
        assertEquals(4L, response.totalAvailableOfType());
    }

    @Test
    @DisplayName("updatePrice - should throw EventNotFoundException when event does not exist")
    void shouldThrowWhenUpdatingPriceOfUnknownEvent() {
        when(eventRepository.existsById(eventId)).thenReturn(false);

        assertThrows(EventNotFoundException.class,
                () -> ticketService.updatePrice(eventId, TicketType.VIP, new TicketUpdateRequestDto(BigDecimal.TEN)));

        verify(ticketRepository, never()).updatePriceOfAvailable(any(), any(), any());
    }

    @Test
    @DisplayName("deleteAvailable - should delete up to the requested quantity")
    void shouldDeleteRequestedQuantity() {
        when(eventRepository.existsById(eventId)).thenReturn(true);
        when(ticketRepository.deleteAvailable(eventId, "HALF", 3)).thenReturn(3);
        when(ticketRepository.countByEventIdAndTicketTypeAndStatus(eventId, TicketType.HALF, TicketStatus.AVAILABLE))
                .thenReturn(7L);

        TicketUpdateResponseDto response = ticketService.deleteAvailable(eventId, TicketType.HALF, 3);

        assertEquals(3, response.affected());
        assertEquals(7L, response.totalAvailableOfType());
    }

    @Test
    @DisplayName("deleteAvailable - should delete every AVAILABLE ticket when quantity is null")
    void shouldDeleteAllAvailableWhenQuantityIsNull() {
        when(eventRepository.existsById(eventId)).thenReturn(true);
        when(ticketRepository.deleteAvailable(eventId, "HALF", Integer.MAX_VALUE)).thenReturn(10);
        when(ticketRepository.countByEventIdAndTicketTypeAndStatus(eventId, TicketType.HALF, TicketStatus.AVAILABLE))
                .thenReturn(0L);

        TicketUpdateResponseDto response = ticketService.deleteAvailable(eventId, TicketType.HALF, null);

        assertEquals(10, response.affected());
        assertEquals(0L, response.totalAvailableOfType());
    }

    @Test
    @DisplayName("deleteAvailable - should throw EventNotFoundException when event does not exist")
    void shouldThrowWhenDeletingFromUnknownEvent() {
        when(eventRepository.existsById(eventId)).thenReturn(false);

        assertThrows(EventNotFoundException.class,
                () -> ticketService.deleteAvailable(eventId, TicketType.HALF, 1));

        verify(ticketRepository, never()).deleteAvailable(any(), eq("HALF"), anyInt());
    }
}
