
package com.example.trading.repo;

import com.example.trading.entity.*;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id=:id")
    Product lockById(Long id);
}
