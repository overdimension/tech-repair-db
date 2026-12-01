package ua.kpi.db.dto;

import java.math.BigDecimal;

public record TopPartByCategoryDto(
        String categoryName,
        String partSku,
        String partName,
        long totalUnitsSold,
        BigDecimal totalRevenue,
        int rankInCategory
) {
}