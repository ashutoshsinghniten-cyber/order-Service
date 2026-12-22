package com.acme.order.service;

import com.acme.order.client.CustomerClient;
import com.acme.order.client.CustomerDto;
import com.acme.order.client.NotificationClient;
import com.acme.order.client.ProductClient;
import com.acme.order.client.ProductDto;
import com.acme.order.client.ReserveStockRequest;
import com.acme.order.client.SendNotificationRequest;
import com.acme.order.domain.OrderEntity;
import com.acme.order.dto.InvoiceResponse;
import com.acme.order.dto.OrderRequest;
import com.acme.order.dto.OrderResponse;
import com.acme.order.exception.ResourceNotFoundException;
import com.acme.order.mapper.OrderMapper;
import com.acme.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;
    private final OrderMapper mapper;
    private final CustomerClient customerClient;
    private final NotificationClient notificationClient;
    private final ProductClient productClient;

    public OrderService(OrderRepository repository,
                        OrderMapper mapper,
                        CustomerClient customerClient,
                        NotificationClient notificationClient,
                        ProductClient productClient) {
        this.repository = repository;
        this.mapper = mapper;
        this.customerClient = customerClient;
        this.notificationClient = notificationClient;
        this.productClient = productClient;
    }

    @Transactional
    public OrderResponse createOrder(OrderRequest request) {
        log.info("Creating order for customerId={} productId={}", request.customerId(), request.productId());

        // 1. Resolve customer from customer-service (API v1 contract).
        CustomerDto customer = customerClient.getCustomer(request.customerId());

        // 2. Resolve product from product-service and reserve the stock (API v1 contract).
        ProductDto product = productClient.getProduct(request.productId());
        productClient.reserveStock(request.productId(), new ReserveStockRequest(customer.getId(), request.quantity()));

        // 3. Persist the order with a snapshot of customer contact details.
        OrderEntity order = new OrderEntity();
        order.setCustomerId(customer.getId());
        order.setProductId(product.getId());
        order.setQuantity(request.quantity());
        order.setCustomerName(customer.getFullName());
        order.setCustomerEmail(customer.getEmail());
        order.setTotalAmount(request.totalAmount());
        OrderEntity saved = repository.save(order);
        log.info("Persisted order id={} for customerId={}", saved.getId(), customer.getId());

        // 4. Fan out an order-confirmation notification (forwards the email downstream).
        notificationClient.sendOrderConfirmation(new SendNotificationRequest(
                customer.getId(),
                customer.getEmail(),
                "Order #" + saved.getId() + " confirmed",
                "Hi " + customer.getFullName() + ", your order of " + request.quantity() + " x "
                        + product.getName() + " has been received."
        ));

        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAll() {
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getByCustomer(Long customerId) {
        return repository.findByCustomerId(customerId).stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public OrderResponse updateStatus(Long id, String status) {
        OrderEntity order = findOrThrow(id);
        log.info("Updating order id={} status {} -> {}", id, order.getStatus(), status);
        order.setStatus(status);
        return mapper.toResponse(repository.save(order));
    }

    @Transactional
    public void delete(Long id) {
        OrderEntity order = findOrThrow(id);
        repository.delete(order);
    }

    /**
     * Builds an invoice. Re-fetches live customer billing details from customer-service
     * so the invoice always reflects the current contact on file (API v1 contract).
     */
    @Transactional(readOnly = true)
    public InvoiceResponse buildInvoice(Long orderId) {
        OrderEntity order = findOrThrow(orderId);
        log.info("Building invoice for order id={}", orderId);
        CustomerDto customer = customerClient.getCustomer(order.getCustomerId());
        return new InvoiceResponse(
                order.getId(),
                customer.getId(),
                customer.getFullName(),
                customer.getEmail(),
                order.getTotalAmount(),
                order.getStatus(),
                Instant.now()
        );
    }

    private OrderEntity findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
    }
}
