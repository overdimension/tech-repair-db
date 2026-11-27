package ua.kpi.db.config;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public class HibernateUtil {
    private static SessionFactory sessionFactory;

    public static synchronized SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            sessionFactory = buildSessionFactory(null);
        }
        return sessionFactory;
    }

    public static synchronized SessionFactory buildSessionFactory(String customDbUrl) {
        Configuration configuration = new Configuration().configure("hibernate.cfg.xml");

        if (customDbUrl != null) {
            configuration.setProperty("hibernate.connection.url", customDbUrl);
        } else {
            //Якщо запущено в Docker, беремо налаштування зі змінних середовища
            String dbHost = System.getenv("DB_HOST");
            String dbPort = System.getenv("DB_PORT");
            String dbName = System.getenv("DB_NAME");
            String dbUser = System.getenv("DB_USER");
            String dbPass = System.getenv("DB_PASSWORD");

            if (dbHost != null && dbName != null) {
                String port = (dbPort != null) ? dbPort : "5432";
                configuration.setProperty("hibernate.connection.url",
                        "jdbc:postgresql://" + dbHost + ":" + port + "/" + dbName);
            }
            if (dbUser != null) {
                configuration.setProperty("hibernate.connection.username", dbUser);
            }
            if (dbPass != null) {
                configuration.setProperty("hibernate.connection.password", dbPass);
            }
        }

        sessionFactory = configuration.buildSessionFactory();
        return sessionFactory;
    }

    public static synchronized void shutdown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
            sessionFactory = null;
        }
    }
}