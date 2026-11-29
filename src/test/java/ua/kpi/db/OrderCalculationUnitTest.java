package ua.kpi.db;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.exception.BusinessValidationException;
import ua.kpi.db.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderCalculationUnitTest {

    @Test
    @DisplayName("Unit: валідація порожньої моделі пристрою до звернення в БД")
    void testValidationRejectsBlankDeviceModel() {
        RepairOrderService service = new RepairOrderService(null);

        assertThrows(BusinessValidationException.class, () ->
                service.createRepairOrder(1, 1, "   ", "Опис", BigDecimal.TEN, List.of()));
    }

    @Test
    @DisplayName("Unit: валідація від'ємної вартості робіт")
    void testValidationRejectsNegativeLaborCost() {
        RepairOrderService service = new RepairOrderService(null);

        assertThrows(BusinessValidationException.class, () ->
                service.createRepairOrder(1, 1, "ASUS", "Опис", new BigDecimal("-100.00"), List.of()));
    }

    @Test
    @DisplayName("Unit: коректне зберігання даних у DTO OrderPartRequest")
    void testOrderPartRequestRecord() {
        OrderPartRequest req = new OrderPartRequest(5, 3);
        assertEquals(5, req.partId());
        assertEquals(3, req.quantity());
    }
}