package com.example.trading;

import com.example.trading.entity.OrderEntity;
import com.example.trading.entity.OrderStatus;
import com.example.trading.entity.Product;
import com.example.trading.repo.OrderRepository;
import com.example.trading.repo.ProductRepository;
import com.example.trading.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PayIdempotencyTest {
    @Mock
    ProductRepository productRepository;
    @Mock
    OrderRepository orderRepository;
    @InjectMocks
    OrderService service;

    private final Object lock = new Object();

    OrderEntity sharedOrder;
    Product sharedProduct;

    @BeforeEach
    void setup() {
        sharedProduct = new Product();
        sharedProduct.setName("Thing");
        sharedProduct.setTotalQuantity(3);

        sharedOrder = new OrderEntity();
        sharedOrder.id = 1L;
        sharedOrder.productId = 1L;
        sharedOrder.quantity = 2;
        sharedOrder.status = OrderStatus.PENDING_PAYMENT;

        when(orderRepository.findById(anyLong())).thenAnswer(inv -> Optional.of(sharedOrder));
        when(productRepository.lockById(anyLong())).thenAnswer(inv -> {
            synchronized (lock) {
                return sharedProduct;
            }
        });

        when(productRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> sharedProduct);
        when(orderRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> {
            OrderEntity o = inv.getArgument(0);
            // update shared order to reflect persisted changes
            sharedOrder.status = o.status;
            sharedOrder.paymentReference = o.paymentReference;
            return o;
        });
    }

    @Test
    void pay_idempotent_on_duplicate_requests() throws Exception {
        // mark reserved
        sharedProduct.setReservedQuantity(2);

        // two concurrent attempts with same payment reference
        ExecutorService ex = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        String paymentRef = "PAY-123";

        Runnable r = () -> {
            try {
                ready.countDown();
                start.await();
                service.pay(sharedOrder.id, paymentRef);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };

        ex.submit(r);
        ex.submit(r);

        ready.await();
        start.countDown();
        ex.shutdown();
        if (!ex.awaitTermination(5, TimeUnit.SECONDS)) throw new RuntimeException("Executor did not terminate in time");

        // confirmed quantity must increase by exactly ord.quantity (not twice)
        assertThat(sharedProduct.getConfirmedQuantity()).isEqualTo(sharedOrder.quantity);
        assertThat(sharedOrder.status).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(sharedOrder.paymentReference).isEqualTo(paymentRef);
    }
}

