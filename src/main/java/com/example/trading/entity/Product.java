
package com.example.trading.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
public class Product {
    @Id
    @GeneratedValue
    private Long id;
    private String name;
    private Integer totalQuantity;
    private Integer reservedQuantity = 0;
    private Integer confirmedQuantity = 0;
    @Version
    private Long version;

    public Integer available() {
        return totalQuantity - reservedQuantity - confirmedQuantity;
    }
}
