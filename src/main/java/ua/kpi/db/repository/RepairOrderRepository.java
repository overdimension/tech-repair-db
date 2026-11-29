package ua.kpi.db.repository;

import org.hibernate.Session;
import ua.kpi.db.model.*;

import java.util.Optional;

public class RepairOrderRepository {

    public Optional<Client> findActiveClientById(Session session, int clientId) {
        Client client = session.createQuery(
                        "FROM Client c WHERE c.id = :id AND c.deletedAt IS NULL", Client.class)
                .setParameter("id", clientId)
                .uniqueResult();
        return Optional.ofNullable(client);
    }

    public Optional<Technician> findTechnicianById(Session session, int technicianId) {
        return Optional.ofNullable(session.get(Technician.class, technicianId));
    }

    public Optional<Part> findPartById(Session session, int partId) {
        return Optional.ofNullable(session.get(Part.class, partId));
    }

    public Optional<RepairOrder> findActiveOrderById(Session session, int orderId) {
        RepairOrder order = session.createQuery(
                        "SELECT DISTINCT o FROM RepairOrder o " +
                                "LEFT JOIN FETCH o.client " +
                                "LEFT JOIN FETCH o.technician " +
                                "LEFT JOIN FETCH o.orderParts op " +
                                "LEFT JOIN FETCH op.part " +
                                "WHERE o.id = :id AND o.deletedAt IS NULL", RepairOrder.class)
                .setParameter("id", orderId)
                .uniqueResult();
        return Optional.ofNullable(order);
    }

    public void saveOrder(Session session, RepairOrder order) {
        session.persist(order);
    }

    public void deleteOrderHard(Session session, RepairOrder order) {
        session.remove(order);
    }
}