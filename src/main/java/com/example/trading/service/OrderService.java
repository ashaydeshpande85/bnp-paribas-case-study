
package com.example.trading.service;

import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import com.example.trading.repo.*;
import com.example.trading.entity.*;

import java.time.*;

@Service
public class OrderService {
    private final ProductRepository p;
    private final OrderRepository o;

    // configurable expiry minutes; default to 15 when property is missing
    @Value("${reservation.expiry-minutes:15}")
    private int expiryMinutes;

    public OrderService(ProductRepository p, OrderRepository o) {
        this.p = p;
        this.o = o;
    }

    @Transactional
    public OrderEntity create(Long productId, int qty) {
        Product prod = p.lockById(productId);
        OrderEntity ord = new OrderEntity();
        ord.productId = productId;
        ord.quantity = qty;
        if (prod.available() >= qty) {
            prod.setReservedQuantity(prod.getReservedQuantity() + qty);
            ord.status = OrderStatus.PENDING_PAYMENT;
        } else ord.status = OrderStatus.REJECTED;
        p.save(prod);
        return o.save(ord);
    }

    @Transactional
    public OrderEntity pay(Long id, String paymentRef) {
        // Load order first to validate it exists and get product id
        OrderEntity ord = o.findById(id).orElseThrow();
        if (ord.status != OrderStatus.PENDING_PAYMENT) throw new RuntimeException("Invalid state");

        // Acquire pessimistic lock on product before making final idempotency check
        Product prod = p.lockById(ord.productId);

        // Re-load order after acquiring DB lock to ensure we see any concurrent updates
        ord = o.findById(id).orElseThrow();
        if (paymentRef.equals(ord.paymentReference)) return ord;
        prod.setReservedQuantity(prod.getReservedQuantity() - ord.quantity);
        prod.setConfirmedQuantity(prod.getConfirmedQuantity() + ord.quantity);
        ord.paymentReference = paymentRef;
        ord.status = OrderStatus.CONFIRMED;
        p.save(prod);
        return o.save(ord);
    }

    @Transactional
    public void expire() {
        var cutoff = LocalDateTime.now().minusMinutes(expiryMinutes);
        var list = o.findByStatusAndCreatedBefore(OrderStatus.PENDING_PAYMENT, cutoff);
        for (var ord : list) {
            Product prod = p.lockById(ord.productId);
            prod.setReservedQuantity(prod.getReservedQuantity() - ord.quantity);
            ord.status = OrderStatus.EXPIRED;
            p.save(prod);
            o.save(ord);
        }
    }
}
