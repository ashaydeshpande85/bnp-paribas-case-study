
package com.example.trading.controller;

import org.springframework.web.bind.annotation.*;
import com.example.trading.service.*;
import com.example.trading.repo.*;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderService s;
    private final OrderRepository r;

    public OrderController(OrderService s, OrderRepository r) {
        this.s = s;
        this.r = r;
    }

    // allow optional paymentRef so clients can create+pay in one request
    public static record Req(Long productId, Integer quantity, String paymentRef) {
    }

    public static record Pay(String paymentRef) {
    }

    @PostMapping
    public Object create(@RequestBody Req req) {
        var ord = s.create(req.productId(), req.quantity());
        // if caller provided a payment reference and order is awaiting payment, confirm immediately
        if (req.paymentRef() != null && !req.paymentRef().isBlank()
                && ord.status == com.example.trading.entity.OrderStatus.PENDING_PAYMENT) {
            return s.pay(ord.id, req.paymentRef());
        }
        return ord;
    }

    @PostMapping("/{id}/pay")
    public Object pay(@PathVariable Long id, @RequestBody Pay p) {
        return s.pay(id, p.paymentRef());
    }

    @GetMapping("/{id}")
    public Object get(@PathVariable Long id) {
        return r.findById(id);
    }
}
