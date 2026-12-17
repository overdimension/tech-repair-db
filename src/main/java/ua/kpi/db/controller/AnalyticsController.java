package ua.kpi.db.controller;

import org.springframework.web.bind.annotation.*;
import ua.kpi.db.dto.TechnicianRevenueDto;
import ua.kpi.db.dto.TopPartByCategoryDto;
import ua.kpi.db.repository.AnalyticsQueryRepository;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsQueryRepository queryRepository;

    public AnalyticsController(AnalyticsQueryRepository queryRepository) {
        this.queryRepository = queryRepository;
    }

    @GetMapping("/technicians")
    public List<TechnicianRevenueDto> getTechnicianReport(
            @RequestParam(defaultValue = "0") BigDecimal minRevenue) {
        return queryRepository.getTechnicianPerformanceReport(minRevenue);
    }

    @GetMapping("/top-parts")
    public List<TopPartByCategoryDto> getTopParts(
            @RequestParam(defaultValue = "1") int topN) {
        return queryRepository.getTopPartsPerCategory(topN);
    }
}
