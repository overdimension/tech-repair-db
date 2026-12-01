package ua.kpi.db.dto;

import ua.kpi.db.model.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record OrderSummaryDto(
        int orderId,
        String clientName,
        String deviceModel,
        OrderStatus status,
        BigDecimal laborCost,
        OffsetDateTime createdAt
) {
}