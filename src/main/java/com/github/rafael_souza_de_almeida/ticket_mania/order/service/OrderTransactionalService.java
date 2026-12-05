package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.TicketUnavailableException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.TicketRepository;
import com.stripe.exception.StripeException;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class OrderTransactionalService {

    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;
    private final RedissonClient redissonClient;

    public OrderTransactionalService(OrderRepository orderRepository, TicketRepository ticketRepository, RedissonClient redissonClient) {
        this.orderRepository = orderRepository;
        this.ticketRepository = ticketRepository;
        this.redissonClient = redissonClient;
    }

    @Transactional
    public OrderResponseDto createWithTransaction(OrderRequestDto dto, UUID userId) {
        Ticket ticket = ticketRepository.findFirstAvailableForUpdate(dto.eventId(), dto.ticketType().name())
                .orElseThrow(() -> new TicketUnavailableException("No available tickets for this event and type."));

        String lockKey = "lock:ticket:" + ticket.getId();
        RLock lock = redissonClient.getLock(lockKey);

        try {
            boolean isLocked = lock.tryLock(0, 10, TimeUnit.SECONDS);

            if (!isLocked) {
                throw new TicketUnavailableException("High traffic volume. This ticket is currently being processed by another user.");
            }

            ticket.setStatus(TicketStatus.RESERVED);
            ticketRepository.save(ticket);

            Order order = new Order();
            order.setTicket(ticket);
            order.setUserId(userId);
            order.setStatus(OrderStatus.PENDING);
            order.setTotalAmount(ticket.getPrice());

            Order savedOrder = orderRepository.save(order);

            return new OrderResponseDto(
                    savedOrder.getId(),
                    savedOrder.getTicket().getId(),
                    savedOrder.getUserId(),
                    savedOrder.getTotalAmount()
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Thread interrupted while waiting for lock", e);

        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
