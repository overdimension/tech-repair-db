package ua.kpi.db;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.kpi.db.config.HibernateUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class TestDatabaseSetup {

    public static final String TEST_DB_URL = "jdbc:postgresql://localhost:5432/tech_repair_test";

    public static SessionFactory initTestSessionFactory() {
        // 1) Спочатку створюємо таблиці в чистій тестовій базі через JDBC
        try {
            String schemaSql = Files.readString(Path.of("migrations/001_initial_schema.sql"));
            try (var conn = java.sql.DriverManager.getConnection(TEST_DB_URL, "repair_admin", "repair_pass");
                 var stmt = conn.createStatement()) {
                stmt.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public;");
                stmt.execute(schemaSql);
            }
        } catch (Exception e) {
            throw new RuntimeException("Не вдалося ініціалізувати тестову БД tech_repair_test", e);
        }

        // 2) Запускаємо Hibernate з перевіркою схеми (validate) на тестовій базі
        HibernateUtil.shutdown();
        return HibernateUtil.buildSessionFactory(TEST_DB_URL);
    }

    public static void cleanTables(SessionFactory sessionFactory) {
        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();
            session.createNativeMutationQuery(
                    "TRUNCATE TABLE order_parts, repair_orders, parts, part_categories, technicians, clients RESTART IDENTITY CASCADE"
            ).executeUpdate();
            tx.commit();
        }
    }
}