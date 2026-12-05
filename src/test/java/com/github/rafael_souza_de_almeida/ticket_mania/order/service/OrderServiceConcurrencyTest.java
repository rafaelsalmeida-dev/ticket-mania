package com.github.rafael_souza_de_almeida.ticket_mania.order.service;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.domain.Event;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.repository.EventRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.Ticket;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketStatus;
import com.github.rafael_souza_de_almeida.ticket_mania.order.domain.enums.TicketType;
import com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order.OrderRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.OrderRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.order.repository.TicketRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.User;
import com.github.rafael_souza_de_almeida.ticket_mania.user.domain.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
@SpringBootTest
@ActiveProfiles("test")
public class OrderServiceConcurrencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private OrderRepository orderRepository;

    @MockitoBean
    private RedissonClient redissonClient;

    private Event event;
    private Ticket ticket;

    @BeforeEach
    void setUp() throws InterruptedException {
        ticketRepository.deleteAll();
        orderRepository.deleteAll();
        eventRepository.deleteAll();

        event = new Event();
        event.setName("Concurrency Test Event");
        event.setPlace("Stadium");
        event.setCapacity(100);
        event.setDate(LocalDateTime.now().plusDays(10));
        event = eventRepository.save(event);

        ticket = new Ticket();
        ticket.setEvent(event);
        ticket.setPrice(new BigDecimal("100.00"));
        ticket.setTicketType(TicketType.VIP);
        ticket.setStatus(TicketStatus.AVAILABLE);
        ticket = ticketRepository.save(ticket);

        RLock grantingLock = org.mockito.Mockito.mock(RLock.class);
        when(grantingLock.tryLock(0, 10, TimeUnit.SECONDS)).thenReturn(true);
        when(redissonClient.getLock(any(String.class))).thenReturn(grantingLock);
        when(redissonClient.getMultiLock(any(RLock[].class))).thenReturn(grantingLock);
    }

    @Test
    void shouldAllowOnlyOneOrderWhen8UsersTryToBuyTheSameTicketSimultaneously() throws InterruptedException {

        int numOfThreads = 8;

        ExecutorService executorService = Executors.newFixedThreadPool(numOfThreads);

        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numOfThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        OrderRequestDto requestDto = new OrderRequestDto(event.getId(), TicketType.VIP, 1);

        for (int i = 0; i < numOfThreads; i++) {
            User fakeUser = new User(UUID.randomUUID(), "User " + i, "user" + i + "@test.com", "secret", Role.ROLE_USER);
            var authToken = new UsernamePasswordAuthenticationToken(fakeUser, null, fakeUser.getAuthorities());

            executorService.submit(() -> {
                try {
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(authToken);
                    SecurityContextHolder.setContext(context);

                    startLatch.await();
                    orderService.create(requestDto);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    SecurityContextHolder.clearContext();
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();

        assertTrue(doneLatch.await(30, TimeUnit.SECONDS), "all buyers should finish in time");

        executorService.shutdown();
        executorService.awaitTermination(5, TimeUnit.SECONDS);

        assertEquals(1, successCount.get(), "Only one purchase should confirm successfully");
        assertEquals(7, failureCount.get(), "Seven requests should fail");

        assertEquals(1, orderRepository.count(), "Only one order should be registered in db");

        Ticket updatedTicket = ticketRepository.findById(ticket.getId()).orElseThrow();
        assertEquals(TicketStatus.RESERVED, updatedTicket.getStatus());
    }

}
