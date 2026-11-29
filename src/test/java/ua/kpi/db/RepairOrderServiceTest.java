package ua.kpi.db;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.*;
import ua.kpi.db.config.HibernateUtil;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.exception.BusinessValidationException;
import ua.kpi.db.exception.InsufficientStockException;
import ua.kpi.db.model.*;
import ua.kpi.db.service.RepairOrderService;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RepairOrderServiceTest {

    private static SessionFactory sessionFactory;
    private RepairOrderService orderService;

    private Client testClient;
    private Technician testTechnician;
    private Part ssdPart;
    private Part pastePart;

    @BeforeAll
    static void initDb() {
        sessionFactory = TestDatabaseSetup.initTestSessionFactory();
    }

    @BeforeEach
    void setUp() {
        TestDatabaseSetup.cleanTables(sessionFactory);
        orderService = new RepairOrderService(sessionFactory);

        //Наповнюємо тестовими сутностями перед кожним тестом
        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();

            testClient = new Client("Іван Петренко", "+380671234567", "ivan@test.ua");
            testTechnician = new Technician("Олексій Майстер", "Ноутбуки", new BigDecimal("500.00"));
            PartCategory category = new PartCategory("Комплектуючі", "Тестова категорія");

            session.persist(testClient);
            session.persist(testTechnician);
            session.persist(category);

            ssdPart = new Part(category, "SSD-512", "SSD 512GB", new BigDecimal("1500.00"), 10);
            pastePart = new Part(category, "MX-4", "Термопаста MX-4", new BigDecimal("300.00"), 2);

            session.persist(ssdPart);
            session.persist(pastePart);

            tx.commit();
        }
    }

    @AfterAll
    static void tearDown() {
        HibernateUtil.shutdown();
    }

    @Test
    @DisplayName("Create: успішне створення замовлення та списання запчастин зі складу")
    void testCreateRepairOrderSuccess() {
        RepairOrder created = orderService.createRepairOrder(
                testClient.getId(),
                testTechnician.getId(),
                "ASUS TUF Gaming F15",
                "Заміна SSD та термопасти",
                new BigDecimal("800.00"),
                List.of(
                        new OrderPartRequest(ssdPart.getId(), 2),
                        new OrderPartRequest(pastePart.getId(), 1)
                )
        );

        assertNotNull(created.getId());
        assertEquals(OrderStatus.NEW, created.getStatus());
        assertEquals(2, created.getOrderParts().size());

        //Перевіряємо оновлені залишки на складі
        try (Session session = sessionFactory.openSession()) {
            Part updatedSsd = session.get(Part.class, ssdPart.getId());
            Part updatedPaste = session.get(Part.class, pastePart.getId());
            assertEquals(8, updatedSsd.getStockQuantity());
            assertEquals(1, updatedPaste.getStockQuantity());
        }
    }

    @Test
    @DisplayName("Create Rollback: відкат транзакції при нестачі запчастин на складі")
    void testCreateRepairOrderRollbackOnInsufficientStock() {
        //Перша деталь є в достатній кількості (1 шт з 10), другої не вистачає (потрібно 5, є 2)
        assertThrows(InsufficientStockException.class, () ->
                orderService.createRepairOrder(
                        testClient.getId(),
                        testTechnician.getId(),
                        "Lenovo IdeaPad",
                        "Апгрейд",
                        new BigDecimal("500.00"),
                        List.of(
                                new OrderPartRequest(ssdPart.getId(), 1),
                                new OrderPartRequest(pastePart.getId(), 5)
                        )
                )
        );

        //Перевіряємо, що транзакція відкотилася: замовлення не створено, SSD не списався
        try (Session session = sessionFactory.openSession()) {
            Long ordersCount = session.createQuery("SELECT COUNT(o) FROM RepairOrder o", Long.class).uniqueResult();
            assertEquals(0L, ordersCount, "Замовлення не мало зберегтися після rollback");

            Part ssdAfterRollback = session.get(Part.class, ssdPart.getId());
            assertEquals(10, ssdAfterRollback.getStockQuantity(), "Кількість SSD мала залишитися незмінною");
        }
    }

    @Test
    @DisplayName("Update: зміна статусу на CANCELLED повертає запчастини на склад")
    void testUpdateOrderStatusCancelReturnsStock() {
        RepairOrder order = orderService.createRepairOrder(
                testClient.getId(), testTechnician.getId(),
                "Dell Latitude", "Діагностика", new BigDecimal("400.00"),
                List.of(new OrderPartRequest(ssdPart.getId(), 3))
        );

        RepairOrder cancelled = orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());

        //Повторна зміна статусу вже скасованого замовлення заборонена
        assertThrows(BusinessValidationException.class, () ->
                orderService.updateOrderStatus(order.getId(), OrderStatus.COMPLETED));

        //Перевіряємо, що 3 SSD повернулися на склад (було 10 -> 7 -> 10)
        try (Session session = sessionFactory.openSession()) {
            Part ssd = session.get(Part.class, ssdPart.getId());
            assertEquals(10, ssd.getStockQuantity());
        }
    }

    @Test
    @DisplayName("Optimistic Locking: виявлення конфлікту при одночасному оновленні")
    void testOptimisticLockingRaceCondition() {
        RepairOrder order = orderService.createRepairOrder(
                testClient.getId(), testTechnician.getId(),
                "MacBook Pro", "Чистка", new BigDecimal("1000.00"), List.of()
        );

        //Імітуємо дві паралельні сесії, які завантажили одну й ту ж версію запису
        Session session1 = sessionFactory.openSession();
        Session session2 = sessionFactory.openSession();

        Transaction tx1 = session1.beginTransaction();
        Transaction tx2 = session2.beginTransaction();

        RepairOrder orderInTx1 = session1.get(RepairOrder.class, order.getId());
        RepairOrder orderInTx2 = session2.get(RepairOrder.class, order.getId());

        //Перший користувач успішно оновлює замовлення (version: 0 -> 1)
        orderInTx1.setStatus(OrderStatus.IN_PROGRESS);
        tx1.commit();
        session1.close();

        //Другий користувач намагається оновити застарілу версію (version: 0)
        orderInTx2.setLaborCost(new BigDecimal("1200.00"));
        assertThrows(PersistenceException.class, tx2::commit);
        if (tx2.isActive()) tx2.rollback();
        session2.close();
    }

    @Test
    @DisplayName("Delete: м'яке видалення (soft delete) та жорстке видалення (hard delete)")
    void testSoftAndHardDelete() {
        RepairOrder completedOrder = orderService.createRepairOrder(
                testClient.getId(), testTechnician.getId(),
                "HP ProBook", "Ремонт", new BigDecimal("600.00"), List.of()
        );
        orderService.updateOrderStatus(completedOrder.getId(), OrderStatus.COMPLETED);

        //М'яке видалення
        orderService.softDeleteOrder(completedOrder.getId());

        try (Session session = sessionFactory.openSession()) {
            RepairOrder inDb = session.get(RepairOrder.class, completedOrder.getId());
            assertNotNull(inDb, "При soft delete запис має залишатися в таблиці");
            assertNotNull(inDb.getDeletedAt(), "Поле deleted_at має бути заповнене");
        }

        //Жорстке видалення скасованого замовлення
        RepairOrder cancelledOrder = orderService.createRepairOrder(
                testClient.getId(), testTechnician.getId(),
                "Acer Aspire", "Тест", new BigDecimal("300.00"),
                List.of(new OrderPartRequest(pastePart.getId(), 1))
        );
        orderService.updateOrderStatus(cancelledOrder.getId(), OrderStatus.CANCELLED);
        orderService.hardDeleteCancelledOrder(cancelledOrder.getId());

        try (Session session = sessionFactory.openSession()) {
            assertNull(session.get(RepairOrder.class, cancelledOrder.getId()),
                    "При hard delete запис має фізично зникнути з БД");
        }
    }
}