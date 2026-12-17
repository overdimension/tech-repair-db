package ua.kpi.db.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.dto.OrderSummaryDto;
import ua.kpi.db.model.OrderStatus;
import ua.kpi.db.model.RepairOrder;
import ua.kpi.db.repository.AnalyticsQueryRepository;
import ua.kpi.db.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class RepairOrderController {

    private final RepairOrderService orderService;
    private final AnalyticsQueryRepository queryRepository;

    public RepairOrderController(RepairOrderService orderService, AnalyticsQueryRepository queryRepository) {
        this.orderService = orderService;
        this.queryRepository = queryRepository;
    }

    public record CreateOrderRequest(
            int clientId,
            Integer technicianId,
            String deviceModel,
            String issueDescription,
            BigDecimal laborCost,
            List<OrderPartRequest> parts
    ) {}

    @GetMapping
    public List<OrderSummaryDto> getOrdersByStatus(
            @RequestParam(defaultValue = "IN_PROGRESS") OrderStatus status,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "0") int offset) {
        return queryRepository.findActiveOrdersByStatus(status, limit, offset);
    }

    @PostMapping
    public ResponseEntity<Map< String, Object>> createOrder(@RequestBody CreateOrderRequest req) {
        RepairOrder created = orderService.createRepairOrder(
                req.clientId(),
                req.technicianId(),
                req.deviceModel(),
                req.issueDescription(),
                req.laborCost(),
                req.parts()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", created.getId(),
                "status", created.getStatus().name()
        ));
    }

    @PatchMapping("/{id}/status")
    public Map<String, Object> updateStatus(
            @PathVariable int id,
            @RequestParam OrderStatus status) {
        RepairOrder updated = orderService.updateOrderStatus(id, status);
        return Map.of(
                "id", updated.getId(),
                "status", updated.getStatus().name()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(@PathVariable int id) {
        orderService.softDeleteOrder(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/hard")
    public ResponseEntity<Void> hardDelete(@PathVariable int id) {
        orderService.hardDeleteCancelledOrder(id);
        return ResponseEntity.noContent().build();
    }
}
