package com.example.trading.repo;

import org.springframework.data.jpa.repository.*;
import com.example.trading.entity.*;

import java.time.*;
import java.util.*;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    List<OrderEntity> findByStatusAndCreatedBefore(OrderStatus s, LocalDateTime t);
}