package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.TicketUnavailableException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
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
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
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
class OrderTransactionalServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private RedissonClient redissonClient;

    @Mock
    private RLock ticketLock;

    @Mock
    private RLock multiLock;

    @InjectMocks
    private OrderTransactionalService orderTransactionalService;

    @Captor
    private ArgumentCaptor<List<Ticket>> ticketsCaptor;

    @Captor
    private ArgumentCaptor<Order> orderCaptor;

    private UUID eventId;
    private UUID userId;
    private OrderRequestDto requestDto;
    private Ticket ticket1;
    private Ticket ticket2;

    @BeforeEach
    void setUp() {
        eventId = UUID.randomUUID();
        userId = UUID.randomUUID();
        requestDto = new OrderRequestDto(eventId, TicketType.FULL, 2);

        ticket1 = availableTicket(new BigDecimal("150.00"));
        ticket2 = availableTicket(new BigDecimal("150.00"));
    }

    @Test
    @DisplayName("createWithTransaction - should reserve the tickets, persist the order and return its summary")
    void shouldReserveTicketsAndCreateOrder() throws InterruptedException {
        when(ticketRepository.findAvailableForUpdate(eventId, "FULL", 2)).thenReturn(List.of(ticket1, ticket2));
        when(redissonClient.getLock(anyString())).thenReturn(ticketLock);
        when(redissonClient.getMultiLock(any(RLock[].class))).thenReturn(multiLock);
        when(multiLock.tryLock(0, 10, TimeUnit.SECONDS)).thenReturn(true);
        when(ticketLock.isHeldByCurrentThread()).thenReturn(true);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(UUID.randomUUID());
            return order;
        });

        OrderResponseDto response = orderTransactionalService.createWithTransaction(requestDto, userId);

        verify(orderRepository, times(1)).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertEquals(OrderStatus.PENDING, savedOrder.getStatus());
        assertEquals(userId, savedOrder.getUserId());
        assertEquals(new BigDecimal("300.00"), savedOrder.getTotalAmount());

        verify(ticketRepository, times(1)).saveAll(ticketsCaptor.capture());
        assertEquals(2, ticketsCaptor.getValue().size());
        for (Ticket ticket : List.of(ticket1, ticket2)) {
            assertEquals(TicketStatus.RESERVED, ticket.getStatus());
            assertSame(savedOrder, ticket.getOrder());
        }

        assertEquals(savedOrder.getId(), response.orderId());
        assertEquals(List.of(ticket1.getId(), ticket2.getId()), response.ticketsIds());
        assertEquals(userId, response.userId());
        assertEquals(new BigDecimal("300.00"), response.totalAmount());

        verify(ticketLock, times(2)).unlock();
    }

    @Test
    @DisplayName("createWithTransaction - should lock each ticket individually by its id")
    void shouldLockEachTicketById() throws InterruptedException {
        when(ticketRepository.findAvailableForUpdate(eventId, "FULL", 2)).thenReturn(List.of(ticket1, ticket2));
        when(redissonClient.getLock(anyString())).thenReturn(ticketLock);
        when(redissonClient.getMultiLock(any(RLock[].class))).thenReturn(multiLock);
        when(multiLock.tryLock(0, 10, TimeUnit.SECONDS)).thenReturn(true);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderTransactionalService.createWithTransaction(requestDto, userId);

        verify(redissonClient).getLock("lock:ticket:" + ticket1.getId());
        verify(redissonClient).getLock("lock:ticket:" + ticket2.getId());
    }

    @Test
    @DisplayName("createWithTransaction - should throw TicketUnavailableException when there are not enough tickets")
    void shouldThrowWhenNotEnoughTickets() {
        when(ticketRepository.findAvailableForUpdate(eventId, "FULL", 2)).thenReturn(List.of(ticket1));

        TicketUnavailableException ex = assertThrows(TicketUnavailableException.class,
                () -> orderTransactionalService.createWithTransaction(requestDto, userId));

        assertTrue(ex.getMessage().contains("Requested: 2"));
        assertTrue(ex.getMessage().contains("available: 1"));
        verifyNoInteractions(redissonClient, orderRepository);
        verify(ticketRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("createWithTransaction - should throw TicketUnavailableException when the lock cannot be acquired")
    void shouldThrowWhenLockIsNotAcquired() throws InterruptedException {
        when(ticketRepository.findAvailableForUpdate(eventId, "FULL", 2)).thenReturn(List.of(ticket1, ticket2));
        when(redissonClient.getLock(anyString())).thenReturn(ticketLock);
        when(redissonClient.getMultiLock(any(RLock[].class))).thenReturn(multiLock);
        when(multiLock.tryLock(0, 10, TimeUnit.SECONDS)).thenReturn(false);
        when(ticketLock.isHeldByCurrentThread()).thenReturn(false);

        assertThrows(TicketUnavailableException.class,
                () -> orderTransactionalService.createWithTransaction(requestDto, userId));

        verify(orderRepository, never()).save(any(Order.class));
        verify(ticketRepository, never()).saveAll(any());
        verify(ticketLock, never()).unlock();
        assertEquals(TicketStatus.AVAILABLE, ticket1.getStatus());
        assertEquals(TicketStatus.AVAILABLE, ticket2.getStatus());
    }

    @Test
    @DisplayName("createWithTransaction - should wrap InterruptedException in a RuntimeException and restore the interrupt flag")
    void shouldWrapInterruptedExceptionAndRestoreFlag() throws InterruptedException {
        when(ticketRepository.findAvailableForUpdate(eventId, "FULL", 2)).thenReturn(List.of(ticket1, ticket2));
        when(redissonClient.getLock(anyString())).thenReturn(ticketLock);
        when(redissonClient.getMultiLock(any(RLock[].class))).thenReturn(multiLock);
        when(multiLock.tryLock(0, 10, TimeUnit.SECONDS)).thenThrow(new InterruptedException("interrupted"));

        assertThrows(RuntimeException.class,
                () -> orderTransactionalService.createWithTransaction(requestDto, userId));

        assertTrue(Thread.interrupted(), "Interrupt flag should have been restored on the current thread");
        verify(orderRepository, never()).save(any(Order.class));
    }

    private static Ticket availableTicket(BigDecimal price) {
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setPrice(price);
        ticket.setTicketType(TicketType.FULL);
        ticket.setStatus(TicketStatus.AVAILABLE);
        return ticket;
    }
}
