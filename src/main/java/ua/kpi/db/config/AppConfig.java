package ua.kpi.db.config;

import org.hibernate.SessionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ua.kpi.db.repository.AnalyticsQueryRepository;
import ua.kpi.db.service.RepairOrderService;

@Configuration
public class AppConfig {

    @Bean(destroyMethod = "close")
    public SessionFactory sessionFactory() {
        return HibernateUtil.getSessionFactory();
    }

    @Bean
    public RepairOrderService repairOrderService(SessionFactory sessionFactory) {
        return new RepairOrderService(sessionFactory);
    }

    @Bean
    public AnalyticsQueryRepository analyticsQueryRepository(SessionFactory sessionFactory) {
        return new AnalyticsQueryRepository(sessionFactory);
    }
}
