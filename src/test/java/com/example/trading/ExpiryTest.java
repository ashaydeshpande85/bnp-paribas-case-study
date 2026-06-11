package com.example.trading;

import com.example.trading.entity.OrderEntity;
import com.example.trading.entity.OrderStatus;
import com.example.trading.entity.Product;
import com.example.trading.repo.OrderRepository;
import com.example.trading.repo.ProductRepository;
import com.example.trading.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ExpiryTest {
    @Mock
    ProductRepository productRepository;
    @Mock
    OrderRepository orderRepository;
    @InjectMocks
    OrderService service;

    private final Object lock = new Object();

    @Test
    void expire_pending_orders_releases_reserved_stock() {
        Product p = new Product();
        p.setName("Gadget");
        p.setTotalQuantity(5);
        p.setReservedQuantity(2);

        OrderEntity ord = new OrderEntity();
        ord.productId = 1L;
        ord.quantity = 2;
        ord.status = OrderStatus.PENDING_PAYMENT;
        ord.created = LocalDateTime.now().minusMinutes(30);
        ord.id = 1L;

        when(orderRepository.findByStatusAndCreatedBefore(eq(OrderStatus.PENDING_PAYMENT), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(ord));

        when(productRepository.lockById(anyLong())).thenAnswer(inv -> {
            synchronized (lock) {
                return p;
            }
        });

        when(productRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> p);
        when(orderRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> {
            OrderEntity o = inv.getArgument(0);
            // reflect saved state
            ord.status = o.status;
            return o;
        });

        // ensure the injected config value is present for the unit test
        ReflectionTestUtils.setField(service, "expiryMinutes", 15);
        service.expire();

        assertThat(ord.status).isEqualTo(OrderStatus.EXPIRED);
        assertThat(p.getReservedQuantity()).isEqualTo(0);
    }
}

