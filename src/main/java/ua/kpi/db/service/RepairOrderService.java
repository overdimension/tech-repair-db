package ua.kpi.db.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.kpi.db.dto.OrderPartRequest;
import ua.kpi.db.exception.BusinessValidationException;
import ua.kpi.db.exception.EntityNotFoundException;
import ua.kpi.db.exception.InsufficientStockException;
import ua.kpi.db.model.*;
import ua.kpi.db.repository.RepairOrderRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public class RepairOrderService {

    private final SessionFactory sessionFactory;
    private final RepairOrderRepository repository;

    public RepairOrderService(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
        this.repository = new RepairOrderRepository();
    }

    /**
     * Сценарій 1 (CREATE): Створення замовлення на ремонт разом із запчастинами
     * та списанням їх зі складу в одній транзакції.
     */
    public RepairOrder createRepairOrder(int clientId,
                                         Integer technicianId,
                                         String deviceModel,
                                         String issueDescription,
                                         BigDecimal laborCost,
                                         List<OrderPartRequest> partRequests) {
        if (deviceModel == null || deviceModel.isBlank()) {
            throw new BusinessValidationException("Модель пристрою не може бути порожньою");
        }
        if (issueDescription == null || issueDescription.isBlank()) {
            throw new BusinessValidationException("Опис несправності є обов'язковим");
        }
        if (laborCost == null || laborCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessValidationException("Вартість робіт не може бути від'ємною");
        }

        Session session = sessionFactory.openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();

            Client client = repository.findActiveClientById(session, clientId)
                    .orElseThrow(() -> new EntityNotFoundException("Активного клієнта з ID=" + clientId + " не знайдено"));

            Technician technician = null;
            if (technicianId != null) {
                technician = repository.findTechnicianById(session, technicianId)
                        .orElseThrow(() -> new EntityNotFoundException("Майстра з ID=" + technicianId + " не знайдено"));
                if (!technician.isActive()) {
                    throw new BusinessValidationException("Майстер " + technician.getFullName() + " зараз неактивний");
                }
            }

            RepairOrder order = new RepairOrder(client, technician, deviceModel, issueDescription, laborCost);
            repository.saveOrder(session, order);
            session.flush();

            if (partRequests != null) {
                for (OrderPartRequest req : partRequests) {
                    if (req.quantity() <= 0) {
                        throw new BusinessValidationException("Кількість запчастин має бути більшою за 0");
                    }

                    Part part = repository.findPartById(session, req.partId())
                            .orElseThrow(() -> new EntityNotFoundException("Запчастину з ID=" + req.partId() + " не знайдено"));

                    if (part.getStockQuantity() < req.quantity()) {
                        throw new InsufficientStockException(
                                String.format("Недостатньо деталей '%s' на складі: доступно %d, потрібно %d",
                                        part.getName(), part.getStockQuantity(), req.quantity()));
                    }

                    part.setStockQuantity(part.getStockQuantity() - req.quantity());
                    order.addPart(part, req.quantity());
                }
            }

            tx.commit();
            return repository.findActiveOrderById(session, order.getId()).orElse(order);
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            if (session.isOpen()) {
                session.close();
            }
        }
    }

    /**
     * Сценарій 2 (UPDATE): Оновлення статусу замовлення з перевіркою стану,
     * оптимістичним блокуванням (@Version) та поверненням запчастин при скасуванні.
     */
    public RepairOrder updateOrderStatus(int orderId, OrderStatus newStatus) {
        Session session = sessionFactory.openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();

            RepairOrder order = repository.findActiveOrderById(session, orderId)
                    .orElseThrow(() -> new EntityNotFoundException("Замовлення з ID=" + orderId + " не знайдено"));

            OrderStatus currentStatus = order.getStatus();
            if (currentStatus == OrderStatus.COMPLETED || currentStatus == OrderStatus.CANCELLED) {
                throw new BusinessValidationException(
                        "Неможливо змінити статус замовлення, яке вже має фінальний статус: " + currentStatus);
            }
            if (currentStatus == newStatus) {
                throw new BusinessValidationException("Замовлення вже перебуває у статусі " + newStatus);
            }

            order.setStatus(newStatus);

            if (newStatus == OrderStatus.COMPLETED) {
                order.setCompletedAt(OffsetDateTime.now());
            } else if (newStatus == OrderStatus.CANCELLED) {
                for (OrderPart op : order.getOrderParts()) {
                    Part part = op.getPart();
                    part.setStockQuantity(part.getStockQuantity() + op.getQuantity());
                }
            }

            tx.commit();
            return order;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            if (session.isOpen()) {
                session.close();
            }
        }
    }

    /**
     * Сценарій 3.1 (SOFT DELETE): М'яке видалення замовлення (архівація без втрати історії для звітів).
     */
    public void softDeleteOrder(int orderId) {
        Session session = sessionFactory.openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();

            RepairOrder order = repository.findActiveOrderById(session, orderId)
                    .orElseThrow(() -> new EntityNotFoundException("Активне замовлення з ID=" + orderId + " не знайдено"));

            if (order.getStatus() == OrderStatus.IN_PROGRESS) {
                throw new BusinessValidationException("Не можна архівувати замовлення, яке зараз у роботі");
            }

            order.setDeletedAt(OffsetDateTime.now());
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            if (session.isOpen()) {
                session.close();
            }
        }
    }

    /**
     * Сценарій 3.2 (HARD DELETE): Фізичне видалення скасованого замовлення з БД.
     */
    public void hardDeleteCancelledOrder(int orderId) {
        Session session = sessionFactory.openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();

            RepairOrder order = session.get(RepairOrder.class, orderId);
            if (order == null) {
                throw new EntityNotFoundException("Замовлення з ID=" + orderId + " не існує");
            }
            if (order.getStatus() != OrderStatus.CANCELLED) {
                throw new BusinessValidationException(
                        "Жорстке видалення дозволено лише для скасованих (CANCELLED) замовлень");
            }

            repository.deleteOrderHard(session, order);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            if (session.isOpen()) {
                session.close();
            }
        }
    }
}