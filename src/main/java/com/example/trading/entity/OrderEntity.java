
package com.example.trading.entity;

import jakarta.persistence.*;

import java.time.*;

@Entity
public class OrderEntity {
    @Id
    @GeneratedValue
    public Long id;
    public Long productId;
    public Integer quantity;
    @Enumerated(EnumType.STRING)
    public OrderStatus status;
    public LocalDateTime created = LocalDateTime.now();
    public String paymentReference;
}
