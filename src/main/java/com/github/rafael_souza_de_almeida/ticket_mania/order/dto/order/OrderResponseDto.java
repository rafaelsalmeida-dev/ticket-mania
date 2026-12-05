package com.github.rafael_souza_de_almeida.ticket_mania.order.dto.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrderResponseDto(
        UUID orderId,
        List<UUID> ticketsIds,
        UUID userId,
        BigDecimal totalAmount
) {
}
