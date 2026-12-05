package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.TicketRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderExpirationJobTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private TicketRepository ticketRepository;

    @InjectMocks
    private OrderExpirationJob orderExpirationJob;

    @Captor
    private ArgumentCaptor<List<Ticket>> ticketsCaptor;

    @Captor
    private ArgumentCaptor<List<Order>> ordersCaptor;

    @Captor
    private ArgumentCaptor<LocalDateTime> thresholdCaptor;

    @Test
    @DisplayName("cancelExpiredOrders - should cancel expired pending orders and release their tickets")
    void shouldCancelExpiredOrdersAndReleaseTickets() {
        Ticket ticket1 = reservedTicket();
        Ticket ticket2 = reservedTicket();
        Order expiredOrder = pendingOrder(ticket1, ticket2);

        when(orderRepository.findByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(expiredOrder));

        orderExpirationJob.cancelExpiredOrders();

        assertEquals(OrderStatus.CANCELLED, expiredOrder.getStatus());
        assertTrue(expiredOrder.getTickets().isEmpty(), "order should no longer hold tickets");

        for (Ticket ticket : List.of(ticket1, ticket2)) {
            assertEquals(TicketStatus.AVAILABLE, ticket.getStatus());
            assertNull(ticket.getOrder(), "released ticket should not point to the cancelled order");
        }

        verify(ticketRepository, times(1)).saveAll(ticketsCaptor.capture());
        assertEquals(2, ticketsCaptor.getValue().size());
        assertSame(ticket1, ticketsCaptor.getValue().get(0));
        assertSame(ticket2, ticketsCaptor.getValue().get(1));

        verify(orderRepository, times(1)).saveAll(ordersCaptor.capture());
        assertEquals(1, ordersCaptor.getValue().size());
        assertSame(expiredOrder, ordersCaptor.getValue().get(0));
    }

    @Test
    @DisplayName("cancelExpiredOrders - should look for PENDING orders created more than 15 minutes ago")
    void shouldUseFifteenMinutesThreshold() {
        when(orderRepository.findByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of());

        LocalDateTime before = LocalDateTime.now();
        orderExpirationJob.cancelExpiredOrders();
        LocalDateTime after = LocalDateTime.now();

        verify(orderRepository).findByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING), thresholdCaptor.capture());

        LocalDateTime threshold = thresholdCaptor.getValue();
        assertTrue(!threshold.isBefore(before.minusMinutes(15)) && !threshold.isAfter(after.minusMinutes(15)),
                "threshold should be 'now - 15 minutes'");
    }

    @Test
    @DisplayName("cancelExpiredOrders - should cancel every expired order found")
    void shouldCancelMultipleExpiredOrders() {
        Ticket ticketA = reservedTicket();
        Ticket ticketB = reservedTicket();
        Order orderA = pendingOrder(ticketA);
        Order orderB = pendingOrder(ticketB);

        when(orderRepository.findByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(orderA, orderB));

        orderExpirationJob.cancelExpiredOrders();

        assertEquals(OrderStatus.CANCELLED, orderA.getStatus());
        assertEquals(OrderStatus.CANCELLED, orderB.getStatus());
        assertEquals(TicketStatus.AVAILABLE, ticketA.getStatus());
        assertEquals(TicketStatus.AVAILABLE, ticketB.getStatus());

        verify(ticketRepository).saveAll(ticketsCaptor.capture());
        assertEquals(2, ticketsCaptor.getValue().size());
    }

    @Test
    @DisplayName("cancelExpiredOrders - should do nothing when there are no expired orders")
    void shouldDoNothingWhenNoExpiredOrders() {
        when(orderRepository.findByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of());

        orderExpirationJob.cancelExpiredOrders();

        verify(ticketRepository, never()).saveAll(anyList());
        verify(orderRepository, never()).saveAll(anyList());
    }

    private static Ticket reservedTicket() {
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setStatus(TicketStatus.RESERVED);
        return ticket;
    }

    private static Order pendingOrder(Ticket... tickets) {
        Order order = new Order();
        order.setId(UUID.randomUUID());
        order.setUserId(UUID.randomUUID());
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now().minusMinutes(20));
        order.setTickets(new ArrayList<>(List.of(tickets)));
        for (Ticket ticket : tickets) {
            ticket.setOrder(order);
        }
        return order;
    }
}
