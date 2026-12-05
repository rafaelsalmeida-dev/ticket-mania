package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.repository.EventRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.mapper.OrderMapper;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Order;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.OrderStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderSummaryDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.EventNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.OrderNotFoundException;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.User;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.enums.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderTransactionalService orderTransactionalService;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private OrderMapper orderMapper;

    @InjectMocks
    private OrderService orderService;

    private UUID eventId;
    private User loggedUser;
    private OrderRequestDto requestDto;

    @BeforeEach
    void setUp() {
        eventId = UUID.randomUUID();
        requestDto = new OrderRequestDto(eventId, TicketType.FULL, 2);
        loggedUser = new User(UUID.randomUUID(), "Test User", "user@test.com", "secret", Role.ROLE_USER);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Object principal) {
        var authToken = new UsernamePasswordAuthenticationToken(principal, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }

    @Test
    @DisplayName("create - should delegate to the transactional service with the logged user id")
    void shouldCreateOrderForLoggedUser() {
        authenticateAs(loggedUser);

        OrderResponseDto expected = new OrderResponseDto(
                UUID.randomUUID(), List.of(UUID.randomUUID(), UUID.randomUUID()), loggedUser.getId(), new BigDecimal("300.00"));

        when(eventRepository.existsById(eventId)).thenReturn(true);
        when(orderTransactionalService.createWithTransaction(requestDto, loggedUser.getId())).thenReturn(expected);

        OrderResponseDto result = orderService.create(requestDto);

        assertEquals(expected, result);
        verify(orderTransactionalService).createWithTransaction(requestDto, loggedUser.getId());
    }

    @Test
    @DisplayName("create - should throw InsufficientAuthenticationException when there is no authentication")
    void shouldThrowWhenUserIsNotAuthenticated() {
        SecurityContextHolder.clearContext();

        assertThrows(InsufficientAuthenticationException.class, () -> orderService.create(requestDto));

        verifyNoInteractions(eventRepository, orderTransactionalService);
    }

    @Test
    @DisplayName("create - should throw InsufficientAuthenticationException when the principal is not a User")
    void shouldThrowWhenPrincipalIsNotAUser() {
        authenticateAs("anonymousUser");

        assertThrows(InsufficientAuthenticationException.class, () -> orderService.create(requestDto));

        verifyNoInteractions(eventRepository, orderTransactionalService);
    }

    @Test
    @DisplayName("create - should throw EventNotFoundException when the event does not exist")
    void shouldThrowWhenEventDoesNotExist() {
        authenticateAs(loggedUser);
        when(eventRepository.existsById(eventId)).thenReturn(false);

        assertThrows(EventNotFoundException.class, () -> orderService.create(requestDto));

        verifyNoInteractions(orderTransactionalService);
    }

    @Test
    @DisplayName("findMyOrders - should return the user's orders mapped to summaries")
    void shouldFindMyOrders() {
        Pageable pageable = PageRequest.of(0, 12);
        Order order = new Order();
        order.setId(UUID.randomUUID());
        OrderSummaryDto summary = summaryOf(order.getId());

        when(orderRepository.findByUserId(loggedUser.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 1));
        when(orderMapper.toSummary(order)).thenReturn(summary);

        Page<OrderSummaryDto> result = orderService.findMyOrders(loggedUser.getId(), pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(summary, result.getContent().get(0));
    }

    @Test
    @DisplayName("findMyOrder - should return the summary of an order owned by the user")
    void shouldFindMyOrder() {
        Order order = new Order();
        order.setId(UUID.randomUUID());
        OrderSummaryDto summary = summaryOf(order.getId());

        when(orderRepository.findByIdAndUserId(order.getId(), loggedUser.getId())).thenReturn(Optional.of(order));
        when(orderMapper.toSummary(order)).thenReturn(summary);

        assertEquals(summary, orderService.findMyOrder(order.getId(), loggedUser.getId()));
    }

    @Test
    @DisplayName("findMyOrder - should throw OrderNotFoundException when the order is not found for the user")
    void shouldThrowWhenOrderNotFound() {
        UUID orderId = UUID.randomUUID();
        when(orderRepository.findByIdAndUserId(orderId, loggedUser.getId())).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.findMyOrder(orderId, loggedUser.getId()));

        verifyNoInteractions(orderMapper);
    }

    private static OrderSummaryDto summaryOf(UUID orderId) {
        return new OrderSummaryDto(orderId, OrderStatus.PENDING, new BigDecimal("150.00"), LocalDateTime.now(), List.of());
    }
}
