package com.github.rafael_souza_de_almeida.ticket_mania.order.service;


import com.github.rafael_souza_de_almeida.ticket_mania.catalog.repository.EventRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.mapper.OrderMapper;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.OrderSummaryDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.EventNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.OrderNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.TicketUnavailableException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.User;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class OrderService {

    private final OrderTransactionalService orderTransactionalService;
    private final OrderRepository orderRepository;
    private final EventRepository eventRepository;
    private final OrderMapper orderMapper;

    public OrderService(OrderTransactionalService orderTransactionalService, OrderRepository orderRepository, EventRepository eventRepository, OrderMapper orderMapper) {
        this.orderTransactionalService = orderTransactionalService;
        this.orderRepository = orderRepository;
        this.eventRepository = eventRepository;
        this.orderMapper = orderMapper;
    }

    public OrderResponseDto create(OrderRequestDto dto) {
        var auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !(auth.getPrincipal() instanceof User loggedUser)) {
            throw new InsufficientAuthenticationException("User is not authenticated or session is invalid.");
        }

        if(!eventRepository.existsById(dto.eventId())) throw new EventNotFoundException("Event not found");


        return orderTransactionalService.createWithTransaction(dto, loggedUser.getId());
    }

    @Transactional
    public Page<OrderSummaryDto> findMyOrders(UUID userId, Pageable pageable) {
        return orderRepository.findByUserId(userId, pageable).map(orderMapper::toSummary);
    }

    @Transactional
    public OrderSummaryDto findMyOrder(UUID orderId, UUID userId) {

        return orderRepository.findByIdAndUserId(orderId, userId)
                .map(orderMapper::toSummary)
                .orElseThrow(() -> new OrderNotFoundException("Order not found."));

    }





}
