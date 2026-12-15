package com.acme.order.contract;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Publishes this service's API contract at GET /contract, generated from the live controllers:
 * every endpoint ("GET /api/v1/orders/{id}") with the field names of its request body and response.
 * <p>
 * The services that call this one compare it with what they rely on, so a renamed field or a moved
 * path turns their health DOWN with the exact difference. Because it is generated from the code, it
 * can never be forgotten when the API changes. It is deliberately not versioned: it stays at /contract
 * even when the API paths move.
 */
@RestController
public class ContractController {

    private static final String BASE_PACKAGE = "com.acme";

    private final RequestMappingHandlerMapping handlerMapping;
    private final String serviceName;

    public ContractController(@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping,
                              @Value("${spring.application.name}") String serviceName) {
        this.handlerMapping = handlerMapping;
        this.serviceName = serviceName;
    }

    @GetMapping("/contract")
    public Map<String, Object> contract() {
        Map<String, Map<String, List<String>>> endpoints = new TreeMap<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            HandlerMethod handler = entry.getValue();
            Class<?> controller = handler.getBeanType();
            if (controller == ContractController.class || !controller.getPackageName().startsWith(BASE_PACKAGE)) {
                continue;
            }
            Map<String, List<String>> shape = new LinkedHashMap<>();
            shape.put("request", requestFields(handler));
            shape.put("response", fieldsOf(handler.getMethod().getGenericReturnType()));
            for (RequestMethod method : entry.getKey().getMethodsCondition().getMethods()) {
                for (String path : entry.getKey().getPatternValues()) {
                    endpoints.put(method.name() + " " + path, shape);
                }
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", serviceName);
        body.put("endpoints", endpoints);
        return body;
    }

    private static List<String> requestFields(HandlerMethod handler) {
        for (MethodParameter parameter : handler.getMethodParameters()) {
            if (parameter.hasParameterAnnotation(RequestBody.class)) {
                return fieldsOf(parameter.getGenericParameterType());
            }
        }
        return List.of();
    }

    /** Field names of a DTO; unwraps List&lt;X&gt; and ResponseEntity&lt;X&gt;. */
    private static List<String> fieldsOf(Type type) {
        if (type instanceof ParameterizedType parameterized) {
            Type[] args = parameterized.getActualTypeArguments();
            return args.length == 1 ? fieldsOf(args[0]) : List.of();
        }
        if (!(type instanceof Class<?> cls) || !cls.getPackageName().startsWith(BASE_PACKAGE)) {
            return List.of();
        }
        if (cls.isRecord()) {
            return Arrays.stream(cls.getRecordComponents()).map(RecordComponent::getName).toList();
        }
        return Arrays.stream(cls.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .toList();
    }
}
