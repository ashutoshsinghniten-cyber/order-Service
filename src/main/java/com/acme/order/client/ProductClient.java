package com.acme.order.client;

import com.acme.order.contract.ContractConfig;
import com.acme.order.contract.ProviderContract;
import com.acme.order.exception.DownstreamServiceException;
import com.acme.order.exception.InsufficientStockException;
import com.acme.order.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@Component
public class ProductClient {

    private static final Logger log = LoggerFactory.getLogger(ProductClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    private final ProviderContract contract;

    public ProductClient(RestTemplate restTemplate,
                         @Value("${clients.product-service.base-url}") String baseUrl,
                         @Qualifier("productServiceContract") ProviderContract contract) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.contract = contract;
    }

    public ProductDto getProduct(Long productId) {
        String url = baseUrl + "/api/v1/products/" + productId;
        log.info("Calling product-service: GET {}", url);
        try {
            ProductDto product = restTemplate.getForObject(url, ProductDto.class);
            if (product == null) {
                throw new DownstreamServiceException("product-service returned empty body for id=" + productId);
            }
            requireFields(product);
            return product;
        } catch (HttpStatusCodeException ex) {
            if (contract.endpointRemoved(ContractConfig.PRODUCT_BY_ID)) {
                log.error("product-service API changed: {} no longer exists", ContractConfig.PRODUCT_BY_ID);
                throw new DownstreamServiceException("product-service API changed: "
                        + ContractConfig.PRODUCT_BY_ID + " no longer exists", ex);
            }
            if (ex.getStatusCode().value() == 404) {
                log.warn("product-service reported product id={} not found", productId);
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            log.error("product-service call failed for id={}", productId, ex);
            throw new DownstreamServiceException("product-service call failed", ex);
        } catch (ResourceAccessException ex) {
            log.error("product-service unreachable or timed out for id={}", productId, ex);
            throw new DownstreamServiceException("product-service is unavailable", ex);
        } catch (RestClientException ex) {
            log.error("product-service call failed for id={}", productId, ex);
            throw new DownstreamServiceException("product-service call failed", ex);
        }
    }

    public void reserveStock(Long productId, ReserveStockRequest request) {
        String url = baseUrl + "/api/v1/products/" + productId + "/reserve";
        log.info("Calling product-service: POST {} (quantity={})", url, request.quantity());
        try {
            restTemplate.postForEntity(url, request, Void.class);
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().value() == 422) {
                log.warn("product-service rejected stock reservation for id={}: {}", productId, ex.getResponseBodyAsString());
                throw new InsufficientStockException("Insufficient stock for product id=" + productId);
            }
            log.error("product-service call failed for id={}: {}", productId, ex.getResponseBodyAsString(), ex);
            throw new DownstreamServiceException("product-service rejected the stock reservation ("
                    + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex);
        } catch (RestClientException ex) {
            log.error("product-service unreachable while reserving stock for id={}", productId, ex);
            throw new DownstreamServiceException("product-service is unavailable", ex);
        }
    }

    /** Fails loudly instead of storing nulls when product-service renamed or removed a field we use. */
    private static void requireFields(ProductDto product) {
        List<String> missing = new ArrayList<>();
        if (product.getId() == null) missing.add("id");
        if (product.getName() == null) missing.add("name");
        if (product.getPrice() == null) missing.add("price");
        if (product.getQuantity() == null) missing.add("quantity");
        if (!missing.isEmpty()) {
            log.error("product-service contract changed: response has no {}", missing);
            throw new DownstreamServiceException("product-service contract changed: response is missing " + missing);
        }
    }
}
