package ua.kpi.db.dto;

import java.math.BigDecimal;

public record TechnicianRevenueDto(
        int technicianId,
        String technicianName,
        String specialization,
        long completedOrders,
        BigDecimal totalLaborRevenue,
        BigDecimal totalPartsRevenue,
        BigDecimal totalRevenue
) {
}