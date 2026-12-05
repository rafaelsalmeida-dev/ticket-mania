package com.github.rafael_souza_de_almeida.ticket_mania.catalog.service;

import com.github.rafael_souza_de_almeida.ticket_mania.catalog.domain.Event;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventRequestDto;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.dto.EventResponseDto;
import com.github.rafael_souza_de_almeida.ticket_mania.catalog.repository.EventRepository;
import com.github.rafael_souza_de_almeida.ticket_mania.mapper.EventMapperImpl;
import com.github.rafael_souza_de_almeida.ticket_mania.order.exception.EventNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock
    private EventRepository eventRepository;

    private EventService eventService;

    private static final String EVENT_NAME = "Flamengo x São Paulo";
    private static final String EVENT_PLACE = "Maracanã";
    private static final int EVENT_CAPACITY = 65000;
    private static final LocalDateTime EVENT_DATE = LocalDateTime.now().plusMonths(6);

    private final Pageable pageable = PageRequest.of(0, 10);

    private Event event;

    @BeforeEach
    void setUp() {
        eventService = new EventService(eventRepository, new EventMapperImpl());

        event = new Event(UUID.randomUUID(), EVENT_NAME, EVENT_DATE, EVENT_PLACE, EVENT_CAPACITY);
    }

    @Test
    @DisplayName("findAll - should return a page with all events mapped to EventResponseDto")
    void shouldReturnAllEventsMapped() {
        when(eventRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponseDto> result = eventService.findAll(pageable);

        assertEquals(1, result.getTotalElements());
        EventResponseDto dto = result.getContent().get(0);
        assertEquals(event.getId(), dto.getId());
        assertEquals(EVENT_NAME, dto.getName());
        assertEquals(EVENT_PLACE, dto.getPlace());
        assertEquals(EVENT_CAPACITY, dto.getCapacity());
        assertEquals(EVENT_DATE, dto.getDate());
    }

    @Test
    @DisplayName("findAll - should return an empty page when there are no events")
    void shouldReturnEmptyPageWhenNoEvents() {
        when(eventRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        Page<EventResponseDto> result = eventService.findAll(pageable);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("findByName - should search by name ignoring case and map the results")
    void shouldFindEventsByName() {
        when(eventRepository.findByNameContainingIgnoreCase("flamengo", pageable))
                .thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<EventResponseDto> result = eventService.findByName("flamengo", pageable);

        assertEquals(1, result.getContent().size());
        assertEquals(EVENT_NAME, result.getContent().get(0).getName());
    }

    @Test
    @DisplayName("create - should build and persist a new Event, returning the mapped response")
    void shouldCreateAndPersistEvent() {
        EventRequestDto requestDto = buildRequestDto();

        EventResponseDto response = eventService.create(requestDto);

        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        verify(eventRepository, times(1)).save(eventCaptor.capture());

        Event savedEvent = eventCaptor.getValue();
        assertEquals(EVENT_NAME, savedEvent.getName());
        assertEquals(EVENT_PLACE, savedEvent.getPlace());
        assertEquals(EVENT_CAPACITY, savedEvent.getCapacity());
        assertEquals(EVENT_DATE, savedEvent.getDate());

        assertEquals(EVENT_NAME, response.getName());
        assertEquals(EVENT_PLACE, response.getPlace());
        assertEquals(EVENT_CAPACITY, response.getCapacity());
        assertEquals(EVENT_DATE, response.getDate());
    }

    @Test
    @DisplayName("update - should overwrite the event fields and return the mapped response")
    void shouldUpdateEvent() {
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventRequestDto requestDto = new EventRequestDto();
        requestDto.setName("Novo nome");
        requestDto.setPlace("Morumbi");
        requestDto.setCapacity(70000);
        requestDto.setDate(EVENT_DATE.plusDays(1));

        EventResponseDto response = eventService.update(requestDto, event.getId());

        assertEquals(event.getId(), response.getId());
        assertEquals("Novo nome", response.getName());
        assertEquals("Morumbi", response.getPlace());
        assertEquals(70000, response.getCapacity());
        assertEquals(EVENT_DATE.plusDays(1), response.getDate());
    }

    @Test
    @DisplayName("update - should throw EventNotFoundException when the event does not exist")
    void shouldThrowWhenUpdatingUnknownEvent() {
        UUID unknownId = UUID.randomUUID();
        when(eventRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThrows(EventNotFoundException.class, () -> eventService.update(buildRequestDto(), unknownId));

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    @DisplayName("delete - should delete an existing event")
    void shouldDeleteEvent() {
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

        eventService.delete(event.getId());

        verify(eventRepository, times(1)).delete(event);
    }

    @Test
    @DisplayName("delete - should throw EventNotFoundException when the event does not exist")
    void shouldThrowWhenDeletingUnknownEvent() {
        UUID unknownId = UUID.randomUUID();
        when(eventRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThrows(EventNotFoundException.class, () -> eventService.delete(unknownId));

        verify(eventRepository, never()).delete(any(Event.class));
    }

    private EventRequestDto buildRequestDto() {
        EventRequestDto dto = new EventRequestDto();
        dto.setName(EVENT_NAME);
        dto.setPlace(EVENT_PLACE);
        dto.setCapacity(EVENT_CAPACITY);
        dto.setDate(EVENT_DATE);
        return dto;
    }
}
