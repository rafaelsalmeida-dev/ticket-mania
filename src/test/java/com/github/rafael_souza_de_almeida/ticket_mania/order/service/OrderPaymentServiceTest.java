package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.core.rabbitMq.RabbitMQConfig;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.OrderNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPaymentServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OrderPaymentService orderPaymentService;

    private UUID orderId;
    private UUID userId;
    private Order order;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();

        orderId = UUID.randomUUID();
        userId = UUID.randomUUID();

        ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setStatus(TicketStatus.RESERVED);

        order = new Order();
        order.setId(orderId);
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("150.00"));
        order.setTickets(new ArrayList<>(List.of(ticket)));
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("fulfillOrder - should mark order COMPLETED and tickets SOLD, publishing the event only after commit")
    void shouldFulfillPendingOrder() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        orderPaymentService.fulfillOrder(orderId, userId);

        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertEquals(TicketStatus.SOLD, ticket.getStatus());
        verify(orderRepository, times(1)).save(order);


        verifyNoInteractions(rabbitTemplate);


        List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
        assertEquals(1, synchronizations.size());
        synchronizations.forEach(TransactionSynchronization::afterCommit);

        verify(rabbitTemplate, times(1)).convertAndSend(
                RabbitMQConfig.EXCHANGE_NAME,
                RabbitMQConfig.ROUTING_KEY,
                orderId.toString());
    }

    @Test
    @DisplayName("fulfillOrder - should throw OrderNotFoundException when order does not exist")
    void shouldThrowWhenOrderNotFound() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderPaymentService.fulfillOrder(orderId, userId));

        verify(orderRepository, never()).save(any(Order.class));
        assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("fulfillOrder - should throw AccessDeniedException when order belongs to another user")
    void shouldThrowWhenOrderBelongsToAnotherUser() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        assertThrows(AccessDeniedException.class,
                () -> orderPaymentService.fulfillOrder(orderId, UUID.randomUUID()));

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(TicketStatus.RESERVED, ticket.getStatus());
        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("fulfillOrder - should throw IllegalStateException when order is already completed")
    void shouldThrowWhenOrderAlreadyCompleted() {
        order.setStatus(OrderStatus.COMPLETED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> orderPaymentService.fulfillOrder(orderId, userId));

        assertEquals("Order is already fulfilled and paid.", ex.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("fulfillOrder - should throw IllegalStateException when order is not PENDING (e.g. CANCELLED)")
    void shouldThrowWhenOrderIsNotPending() {
        order.setStatus(OrderStatus.CANCELLED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> orderPaymentService.fulfillOrder(orderId, userId));

        assertEquals("Order is not pending.", ex.getMessage());
        assertEquals(TicketStatus.RESERVED, ticket.getStatus());
        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(rabbitTemplate);
    }
}
