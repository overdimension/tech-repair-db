package ua.kpi.db.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "order_parts")
public class OrderPart {

    @EmbeddedId
    private OrderPartId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("orderId")
    @JoinColumn(name = "order_id")
    private RepairOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("partId")
    @JoinColumn(name = "part_id")
    private Part part;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "price_at_moment", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceAtMoment;

    public OrderPart() {}

    public OrderPart(RepairOrder order, Part part, int quantity, BigDecimal priceAtMoment) {
        this.id = new OrderPartId(order.getId(), part.getId());
        this.order = order;
        this.part = part;
        this.quantity = quantity;
        this.priceAtMoment = priceAtMoment;
    }

    public OrderPartId getId() { return id; }
    public RepairOrder getOrder() { return order; }
    public Part getPart() { return part; }
    public int getQuantity() { return quantity; }
    public BigDecimal getPriceAtMoment() { return priceAtMoment; }
}