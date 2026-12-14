package com.acme.order.controller;

import com.acme.order.dto.InvoiceResponse;
import com.acme.order.dto.OrderRequest;
import com.acme.order.dto.OrderResponse;
import com.acme.order.service.OrderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody OrderRequest request) {
        log.info("POST /api/v1/orders");
        return service.createOrder(request);
    }

    @GetMapping("/{id}")
    public OrderResponse getById(@PathVariable Long id) {
        log.info("GET /api/v1/orders/{}", id);
        return service.getById(id);
    }

    @GetMapping("/{id}/invoice")
    public InvoiceResponse getInvoice(@PathVariable Long id) {
        log.info("GET /api/v1/orders/{}/invoice", id);
        return service.buildInvoice(id);
    }

    @GetMapping
    public List<OrderResponse> getAll() {
        log.info("GET /api/v1/orders");
        return service.getAll();
    }

    @GetMapping("/customer/{customerId}")
    public List<OrderResponse> getByCustomer(@PathVariable Long customerId) {
        log.info("GET /api/v1/orders/customer/{}", customerId);
        return service.getByCustomer(customerId);
    }

    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @RequestParam String status) {
        log.info("PATCH /api/v1/orders/{}/status -> {}", id, status);
        return service.updateStatus(id, status);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("DELETE /api/v1/orders/{}", id);
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
