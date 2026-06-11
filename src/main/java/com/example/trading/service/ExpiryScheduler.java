
package com.example.trading.service;

import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.*;

@Component
public class ExpiryScheduler {
    private final OrderService s;

    public ExpiryScheduler(OrderService s) {
        this.s = s;
    }

    @Scheduled(fixedDelay = 60000)
    public void run() {
        s.expire();
    }
}
