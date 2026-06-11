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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ConcurrencyTest {
	@Mock
	ProductRepository productRepository;
	@Mock
	OrderRepository orderRepository;
	@InjectMocks
	OrderService service;

	private final ReentrantLock lock = new ReentrantLock();

	@BeforeEach
	void setup() {
		// nothing here; individual tests set up mocks
	}

	@Test
	void create_many_concurrent_orders_no_oversell() throws Exception {
		Product p = new Product();
		p.setName("Widget");
		p.setTotalQuantity(10);
		p.setReservedQuantity(0);
		p.setConfirmedQuantity(0);

		ConcurrentLinkedQueue<OrderEntity> savedOrders = new ConcurrentLinkedQueue<>();
		AtomicLong idGen = new AtomicLong(1);

		// lockById simulates a DB pessimistic lock by acquiring a ReentrantLock
		when(productRepository.lockById(anyLong())).thenAnswer(inv -> {
			lock.lock();
			return p;
		});

		doAnswer(inv -> {
			// simulate save by returning product and releasing the lock to allow next locker
			try {
				return p;
			} finally {
				if (lock.isHeldByCurrentThread()) lock.unlock();
			}
		}).when(productRepository).save(org.mockito.ArgumentMatchers.any());

		when(orderRepository.save(org.mockito.ArgumentMatchers.any(OrderEntity.class))).thenAnswer(inv -> {
			OrderEntity o = inv.getArgument(0);
			o.id = idGen.getAndIncrement();
			savedOrders.add(o);
			return o;
		});

		// we read savedOrders directly; no need to stub orderRepository.findAll()

		int threads = 40;
		ExecutorService ex = Executors.newFixedThreadPool(threads);
		CountDownLatch ready = new CountDownLatch(threads);
		CountDownLatch start = new CountDownLatch(1);

		for (int i = 0; i < threads; i++) {
			ex.submit(() -> {
				try {
					ready.countDown();
					start.await();
					service.create(1L, 1);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
		}

		ready.await();
		start.countDown();
		ex.shutdown();
		if (!ex.awaitTermination(5, TimeUnit.SECONDS)) throw new RuntimeException("Executor did not terminate in time");

		List<OrderEntity> orders = new ArrayList<>(savedOrders);

		int reservedPlusConfirmed = p.getReservedQuantity() + p.getConfirmedQuantity();
		assertThat(reservedPlusConfirmed).isLessThanOrEqualTo(p.getTotalQuantity());
		long pending = orders.stream().filter(o -> o.status == OrderStatus.PENDING_PAYMENT).count();
		assertThat(pending).isEqualTo(p.getReservedQuantity().longValue());
	}
}