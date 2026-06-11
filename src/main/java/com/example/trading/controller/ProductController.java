
package com.example.trading.controller;

import org.springframework.web.bind.annotation.*;
import com.example.trading.repo.*;
import com.example.trading.entity.*;

@RestController
@RequestMapping("/products")
public class ProductController {
    private final ProductRepository repo;

    public ProductController(ProductRepository r) {
        repo = r;
    }

    @PostMapping
    public Product create(@RequestBody Product p) {
        return repo.save(p);
    }

    @GetMapping("/{id}")
    public Product get(@PathVariable Long id) {
        return repo.findById(id).orElseThrow();
    }
}
