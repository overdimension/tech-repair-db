package ua.kpi.db.repository;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import ua.kpi.db.dto.OrderSummaryDto;
import ua.kpi.db.dto.TechnicianRevenueDto;
import ua.kpi.db.dto.TopPartByCategoryDto;
import ua.kpi.db.model.OrderStatus;
import ua.kpi.db.model.Part;

import java.math.BigDecimal;
import java.util.List;

public class AnalyticsQueryRepository {

    private final SessionFactory sessionFactory;

    public AnalyticsQueryRepository(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    /**
     * Простий SELECT №1: Отримання активних (не видалених) замовлень за статусом
     * з JOIN до клієнта, сортуванням за датою та пагінацією (LIMIT / OFFSET).
     */
    public List<OrderSummaryDto> findActiveOrdersByStatus(OrderStatus status, int limit, int offset) {
        try (Session session = sessionFactory.openSession()) {
            return session.createQuery(
                            "SELECT new ua.kpi.db.dto.OrderSummaryDto(" +
                                    "  o.id, c.fullName, o.deviceModel, o.status, o.laborCost, o.createdAt" +
                                    ") " +
                                    "FROM RepairOrder o " +
                                    "JOIN o.client c " +
                                    "WHERE o.status = :status AND o.deletedAt IS NULL " +
                                    "ORDER BY o.createdAt DESC", OrderSummaryDto.class)
                    .setParameter("status", status)
                    .setFirstResult(offset)
                    .setMaxResults(limit)
                    .getResultList();
        }
    }

    /**
     * Простий SELECT №2: Пошук запчастин у наявності за назвою або артикулом (LIKE)
     * з сортуванням за ціною.
     */
    public List<Part> searchAvailableParts(String keyword) {
        String pattern = "%" + keyword.toLowerCase().trim() + "%";
        try (Session session = sessionFactory.openSession()) {
            return session.createQuery(
                            "FROM Part p " +
                                    "JOIN FETCH p.category " +
                                    "WHERE p.stockQuantity > 0 " +
                                    "  AND (LOWER(p.name) LIKE :pattern OR LOWER(p.sku) LIKE :pattern) " +
                                    "ORDER BY p.unitPrice ASC", Part.class)
                    .setParameter("pattern", pattern)
                    .getResultList();
        }
    }

    /**
     * Аналітичний запит №1: Ефективність та дохідність майстрів.
     * Використовує: 4 таблиці (JOIN), агрегації (COUNT, SUM), GROUP BY, HAVING.
     */
    public List<TechnicianRevenueDto> getTechnicianPerformanceReport(BigDecimal minTotalRevenue) {
        String sql = """
                WITH order_parts_totals AS (
                    SELECT
                        op.order_id,
                        SUM(op.quantity * op.price_at_moment) AS parts_sum
                    FROM order_parts op
                    GROUP BY op.order_id
                )
                SELECT
                    t.id AS technician_id,
                    t.full_name AS technician_name,
                    t.specialization,
                    COUNT(ro.id) AS completed_orders,
                    COALESCE(SUM(ro.labor_cost), 0) AS total_labor_revenue,
                    COALESCE(SUM(opt.parts_sum), 0) AS total_parts_revenue,
                    COALESCE(SUM(ro.labor_cost + COALESCE(opt.parts_sum, 0)), 0) AS total_revenue
                FROM technicians t
                JOIN repair_orders ro ON t.id = ro.technician_id
                LEFT JOIN order_parts_totals opt ON ro.id = opt.order_id
                WHERE ro.status = 'COMPLETED'
                GROUP BY t.id, t.full_name, t.specialization
                HAVING COALESCE(SUM(ro.labor_cost + COALESCE(opt.parts_sum, 0)), 0) >= :minRevenue
                ORDER BY total_revenue DESC
                """;

        try (Session session = sessionFactory.openSession()) {
            List<Object[]> rows = session.createNativeQuery(sql, Object[].class)
                    .setParameter("minRevenue", minTotalRevenue)
                    .getResultList();

            return rows.stream()
                    .map(r -> new TechnicianRevenueDto(
                            ((Number) r[0]).intValue(),
                            (String) r[1],
                            (String) r[2],
                            ((Number) r[3]).longValue(),
                            (BigDecimal) r[4],
                            (BigDecimal) r[5],
                            (BigDecimal) r[6]
                    ))
                    .toList();
        }
    }

    /**
     * Аналітичний запит №2: Топ-N найприбутковіших запчастин у кожній категорії.
     * Використовує: CTE (WITH), JOIN 4 таблиць, віконну функцію ROW_NUMBER() OVER (PARTITION BY ...).
     */
    public List<TopPartByCategoryDto> getTopPartsPerCategory(int topN) {
        String sql = """
                WITH part_sales_stats AS (
                    SELECT
                        pc.name AS category_name,
                        p.sku AS part_sku,
                        p.name AS part_name,
                        SUM(op.quantity) AS total_units_sold,
                        SUM(op.quantity * op.price_at_moment) AS total_revenue,
                        ROW_NUMBER() OVER (
                            PARTITION BY pc.id
                            ORDER BY SUM(op.quantity * op.price_at_moment) DESC, SUM(op.quantity) DESC
                        ) AS rank_in_category
                    FROM part_categories pc
                    JOIN parts p ON pc.id = p.category_id
                    JOIN order_parts op ON p.id = op.part_id
                    JOIN repair_orders ro ON op.order_id = ro.id
                    WHERE ro.status = 'COMPLETED'
                    GROUP BY pc.id, pc.name, p.sku, p.name
                )
                SELECT
                    category_name,
                    part_sku,
                    part_name,
                    total_units_sold,
                    total_revenue,
                    rank_in_category
                FROM part_sales_stats
                WHERE rank_in_category <= :topN
                ORDER BY category_name ASC, rank_in_category ASC
                """;

        try (Session session = sessionFactory.openSession()) {
            List<Object[]> rows = session.createNativeQuery(sql, Object[].class)
                    .setParameter("topN", topN)
                    .getResultList();

            return rows.stream()
                    .map(r -> new TopPartByCategoryDto(
                            (String) r[0],
                            (String) r[1],
                            (String) r[2],
                            ((Number) r[3]).longValue(),
                            (BigDecimal) r[4],
                            ((Number) r[5]).intValue()
                    ))
                    .toList();
        }
    }
}