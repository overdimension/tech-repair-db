package ua.kpi.db;

import org.hibernate.SessionFactory;
import ua.kpi.db.config.HibernateUtil;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.dto.OrderSummaryDto;
import ua.kpi.db.dto.TechnicianRevenueDto;
import ua.kpi.db.dto.TopPartByCategoryDto;
import ua.kpi.db.model.OrderStatus;
import ua.kpi.db.model.RepairOrder;
import ua.kpi.db.repository.AnalyticsQueryRepository;
import ua.kpi.db.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        System.out.println("TechRepair DB: Запуск демонстрації");

        SessionFactory sessionFactory = HibernateUtil.getSessionFactory();
        RepairOrderService orderService = new RepairOrderService(sessionFactory);
        AnalyticsQueryRepository queryRepo = new AnalyticsQueryRepository(sessionFactory);

        try {
            //1) Простий SELECT: активні замовлення в роботі
            System.out.println("\n1. Замовлення у статусі IN_PROGRESS");
            List<OrderSummaryDto> inProgress = queryRepo.findActiveOrdersByStatus(OrderStatus.IN_PROGRESS, 10, 0);
            inProgress.forEach(o -> System.out.printf("ID: %d | Клієнт: %s | Пристрій: %s | Робота: %.2f грн%n",
                    o.orderId(), o.clientName(), o.deviceModel(), o.laborCost()));

            //2) Аналітика 1: Дохідність майстрів
            System.out.println("\n2. Звіт по ефективності майстрів (дохід >= 3000 грн)");
            List<TechnicianRevenueDto> techReport = queryRepo.getTechnicianPerformanceReport(new BigDecimal("3000.00"));
            techReport.forEach(t -> System.out.printf("%s (%s) | Замовлень: %d | Загальний дохід: %.2f грн%n",
                    t.technicianName(), t.specialization(), t.completedOrders(), t.totalRevenue()));

            //3) Аналітика 2: Топ-1 запчастин у кожній категорії
            System.out.println("\n3. Топ-1 найприбутковіша запчастина в кожній категорії");
            List<TopPartByCategoryDto> topParts = queryRepo.getTopPartsPerCategory(1);
            topParts.forEach(p -> System.out.printf("[%s] %s (%s) - продано: %d шт, виручка: %.2f грн%n",
                    p.categoryName(), p.partName(), p.partSku(), p.totalUnitsSold(), p.totalRevenue()));

            //4) Транзакційний сценарій: створення нового замовлення та списання запчастини
            System.out.println("\n4. Демонстрація створення замовлення в транзакції");
            RepairOrder newOrder = orderService.createRepairOrder(
                    1,
                    2,
                    "ASUS ZenBook 14",
                    "Планова чистка та заміна термопасти",
                    new BigDecimal("650.00"),
                    List.of(new OrderPartRequest(5, 1)) //Термопаста MX-4 (ID=5)
            );
            System.out.println("Створено нове замовлення з ID=" + newOrder.getId() + ", статус: " + newOrder.getStatus());

            //5) Оновлення статусу замовлення
            RepairOrder updated = orderService.updateOrderStatus(newOrder.getId(), OrderStatus.COMPLETED);
            System.out.println("Статус замовлення ID=" + updated.getId() + " оновлено на: " + updated.getStatus());

        } finally {
            HibernateUtil.shutdown();
            System.out.println("\nРоботу завершено коректно");
        }
    }
}