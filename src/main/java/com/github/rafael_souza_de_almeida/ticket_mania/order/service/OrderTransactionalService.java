package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.TicketUnavailableException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.TicketRepository;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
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

        List<Ticket> tickets = ticketRepository.findAvailableForUpdate(
                dto.eventId(),
                dto.ticketType().name(),
                dto.quantity()
        );

        if (tickets.size() < dto.quantity()) {
            throw new TicketUnavailableException(
                    "Insufficient available tickets for this event and type. Requested: "
                            + dto.quantity() + ", available: " + tickets.size()
            );
        }

        RLock[] locks = tickets.stream().map(ticket -> redissonClient.getLock("lock:ticket:" + ticket.getId()))
                .toArray(RLock[]::new);

        RLock multiLock = redissonClient.getMultiLock(locks);


        try {
            boolean isLocked = multiLock.tryLock(0, 10, TimeUnit.SECONDS);

            if (!isLocked) {
                throw new TicketUnavailableException("High traffic volume. This ticket is currently being processed by another user.");
            }

            BigDecimal totalAmount = tickets.stream().map(ticket -> ticket.getPrice()).reduce(BigDecimal.ZERO, BigDecimal::add);

            Order order = new Order();
            order.setTickets(tickets);
            order.setUserId(userId);
            order.setStatus(OrderStatus.PENDING);
            order.setTotalAmount(totalAmount);

            Order savedOrder = orderRepository.save(order);

            tickets.forEach(ticket -> {
                ticket.setStatus(TicketStatus.RESERVED);
                ticket.setOrder(savedOrder);
            });
            ticketRepository.saveAll(tickets);


            List<UUID> ticketIds = tickets.stream().map(Ticket::getId).toList();

            return new OrderResponseDto(
                    savedOrder.getId(),
                    ticketIds,
                    savedOrder.getUserId(),
                    savedOrder.getTotalAmount()
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Thread interrupted while waiting for lock", e);

        } finally {
            for (RLock lock : locks) {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }
    }
}
