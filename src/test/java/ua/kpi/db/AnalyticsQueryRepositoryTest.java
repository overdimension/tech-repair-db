package ua.kpi.db;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.*;
import ua.kpi.db.config.HibernateUtil;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.dto.OrderSummaryDto;
import ua.kpi.db.dto.TechnicianRevenueDto;
import ua.kpi.db.dto.TopPartByCategoryDto;
import ua.kpi.db.model.*;
import ua.kpi.db.repository.AnalyticsQueryRepository;
import ua.kpi.db.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsQueryRepositoryTest {

    private static SessionFactory sessionFactory;
    private AnalyticsQueryRepository queryRepository;
    private RepairOrderService orderService;

    @BeforeAll
    static void initDb() {
        sessionFactory = TestDatabaseSetup.initTestSessionFactory();
    }

    @BeforeEach
    void setUp() {
        TestDatabaseSetup.cleanTables(sessionFactory);
        queryRepository = new AnalyticsQueryRepository(sessionFactory);
        orderService = new RepairOrderService(sessionFactory);

        int clientId;
        int tech1Id;
        int tech2Id;
        int ssd512Id;
        int ssd1tbId;
        int ram16Id;

        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();

            Client client = new Client("Олена Клієнт", "+380501112233", "olena@test.ua");
            Technician tech1 = new Technician("Коваленко Олексій", "BGA-пайка", new BigDecimal("650.00"));
            Technician tech2 = new Technician("Бондаренко Дмитро", "Апгрейд", new BigDecimal("450.00"));

            PartCategory ssdCat = new PartCategory("SSD", "Накопичувачі");
            PartCategory ramCat = new PartCategory("RAM", "Пам'ять");

            session.persist(client);
            session.persist(tech1);
            session.persist(tech2);
            session.persist(ssdCat);
            session.persist(ramCat);

            Part ssd512 = new Part(ssdCat, "SSD-512", "Kingston 512GB", new BigDecimal("1500.00"), 10);
            Part ssd1tb = new Part(ssdCat, "SSD-1024", "Samsung 1TB", new BigDecimal("3000.00"), 10);
            Part ram16 = new Part(ramCat, "RAM-16", "Crucial 16GB", new BigDecimal("1200.00"), 10);
            Part outOfStock = new Part(ramCat, "RAM-32", "Kingston 32GB", new BigDecimal("2500.00"), 0);

            session.persist(ssd512);
            session.persist(ssd1tb);
            session.persist(ram16);
            session.persist(outOfStock);

            tx.commit();

            clientId = client.getId();
            tech1Id = tech1.getId();
            tech2Id = tech2.getId();
            ssd512Id = ssd512.getId();
            ssd1tbId = ssd1tb.getId();
            ram16Id = ram16.getId();
        }

        //Замовлення 1 (tech1): робота 1000 + 1x Samsung 1TB (3000) = 4000 (COMPLETED)
        RepairOrder o1 = orderService.createRepairOrder(
                clientId, tech1Id, "ASUS ROG", "Заміна SSD", new BigDecimal("1000.00"),
                List.of(new OrderPartRequest(ssd1tbId, 1))
        );
        orderService.updateOrderStatus(o1.getId(), OrderStatus.COMPLETED);

        //Замовлення 2 (tech2): робота 500 + 1x Kingston 512GB (1500) + 1x Crucial 16GB (1200) = 3200 (COMPLETED)
        RepairOrder o2 = orderService.createRepairOrder(
                clientId, tech2Id, "Lenovo Legion", "Апгрейд", new BigDecimal("500.00"),
                List.of(new OrderPartRequest(ssd512Id, 1), new OrderPartRequest(ram16Id, 1))
        );
        orderService.updateOrderStatus(o2.getId(), OrderStatus.COMPLETED);

        //Замовлення 3 (tech2): в роботі (не має враховуватись у COMPLETED аналітиці)
        orderService.createRepairOrder(
                clientId, tech2Id, "Acer Nitro", "Діагностика", new BigDecimal("400.00"), List.of()
        );
    }

    @AfterAll
    static void tearDown() {
        HibernateUtil.shutdown();
    }

    @Test
    @DisplayName("Simple SELECT 1: фільтрація замовлень за статусом та пагінація")
    void testFindActiveOrdersByStatusWithPagination() {
        List<OrderSummaryDto> completed = queryRepository.findActiveOrdersByStatus(OrderStatus.COMPLETED, 10, 0);
        assertEquals(2, completed.size());

        List<OrderSummaryDto> page2 = queryRepository.findActiveOrdersByStatus(OrderStatus.COMPLETED, 1, 1);
        assertEquals(1, page2.size());

        List<OrderSummaryDto> newOrders = queryRepository.findActiveOrdersByStatus(OrderStatus.NEW, 10, 0);
        assertEquals(1, newOrders.size());
        assertEquals("Acer Nitro", newOrders.get(0).deviceModel());
    }

    @Test
    @DisplayName("Simple SELECT 2: пошук запчастин у наявності за назвою")
    void testSearchAvailableParts() {
        //Kingston 32GB має залишок 0, тому має повернутись лише Kingston 512GB
        List<Part> found = queryRepository.searchAvailableParts("kingston");
        assertEquals(1, found.size());
        assertEquals("SSD-512", found.get(0).getSku());
    }

    @Test
    @DisplayName("Analytics 1: звіт по дохідності майстрів (JOIN + GROUP BY + HAVING)")
    void testTechnicianPerformanceReport() {
        List<TechnicianRevenueDto> report = queryRepository.getTechnicianPerformanceReport(new BigDecimal("3500.00"));

        //Фільтр HAVING >= 3500 має залишити тільки Коваленка (4000.00)
        assertEquals(1, report.size());
        assertEquals("Коваленко Олексій", report.get(0).technicianName());
        assertEquals(0, new BigDecimal("4000.00").compareTo(report.get(0).totalRevenue()));
    }

    @Test
    @DisplayName("Analytics 2: топ-1 запчастин у кожній категорії (CTE + ROW_NUMBER)")
    void testTopPartsPerCategoryWindowFunction() {
        List<TopPartByCategoryDto> top1PerCat = queryRepository.getTopPartsPerCategory(1);

        //2 категорії (RAM та SSD) -> по 1 найприбутковішій деталі в кожній
        assertEquals(2, top1PerCat.size());

        TopPartByCategoryDto topRam = top1PerCat.get(0);
        assertEquals("RAM", topRam.categoryName());
        assertEquals("RAM-16", topRam.partSku());
        assertEquals(1, topRam.rankInCategory());

        TopPartByCategoryDto topSsd = top1PerCat.get(1);
        assertEquals("SSD", topSsd.categoryName());
        assertEquals("SSD-1024", topSsd.partSku());
        assertEquals(1, topSsd.rankInCategory());
    }
}