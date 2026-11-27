package ua.kpi.db.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OrderPartId implements Serializable {

    @Column(name = "order_id")
    private Integer orderId;

    @Column(name = "part_id")
    private Integer partId;

    public OrderPartId() {}

    public OrderPartId(Integer orderId, Integer partId) {
        this.orderId = orderId;
        this.partId = partId;
    }

    public Integer getOrderId() { return orderId; }
    public Integer getPartId() { return partId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OrderPartId that)) return false;
        return Objects.equals(orderId, that.orderId) && Objects.equals(partId, that.partId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, partId);
    }
}