package ua.kpi.db;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.*;
import ua.kpi.db.config.HibernateUtil;
import ua.kpi.db.model.Client;
import ua.kpi.db.model.PartCategory;

import static org.junit.jupiter.api.Assertions.*;

class HibernateSchemaValidationTest {

    private static SessionFactory sessionFactory;

    @BeforeAll
    static void setUp() {
        sessionFactory = TestDatabaseSetup.initTestSessionFactory();
    }

    @BeforeEach
    void cleanDb() {
        TestDatabaseSetup.cleanTables(sessionFactory);
    }

    @AfterAll
    static void tearDown() {
        HibernateUtil.shutdown();
    }

    @Test
    @DisplayName("Перевірка з'єднання з БД та мапінгу сутностей Hibernate")
    void testHibernateEntitiesMappingAndBasicPersist() {
        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();

            Client client = new Client("Тестовий Клієнт", "+380990001122", "test@kpi.ua");
            PartCategory category = new PartCategory("Тестова категорія", "Опис");

            session.persist(client);
            session.persist(category);
            tx.commit();

            assertNotNull(client.getId(), "ID клієнта має бути згенерований БД");
            assertNotNull(category.getId(), "ID категорії має бути згенерований БД");
        }
    }
}