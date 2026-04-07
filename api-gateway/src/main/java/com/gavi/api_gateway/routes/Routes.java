package com.gavi.api_gateway.routes;

import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.filter.CircuitBreakerFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.filter.FilterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.http.HttpStatus;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.setPath;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;

import java.net.URI;


@Configuration
public class Routes {

    private HandlerFilterFunction<ServerResponse, ServerResponse> routeTarget(String uri) {
        return (request, next) -> {
            ServerRequest modified = ServerRequest.from(request)
                    .attribute(MvcUtils.GATEWAY_REQUEST_URL_ATTR, URI.create(uri))
                    .build();
            return next.handle(modified);
        };
    }

    private HandlerFilterFunction<ServerResponse, ServerResponse> swaggerTarget(String baseUri) {
        return (request, next) -> {
            ServerRequest modified = ServerRequest.from(request)
                    .attribute(MvcUtils.GATEWAY_REQUEST_URL_ATTR, URI.create(baseUri))
                    .build();
            return next.handle(modified);
        };
    }

    private HandlerFilterFunction<ServerResponse, ServerResponse> secureRoute() {
        return (request, next) -> {

            String path = request.path();

            // ✅ Allow Swagger endpoints without auth
            if (path.contains("/v3/api-docs") || path.contains("/swagger-ui")) {
                return next.handle(request);
            }

            try {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
                    return ServerResponse.status(HttpStatus.UNAUTHORIZED).body("Missing or invalid token");
                }
                return next.handle(request);
            } catch (Exception e) {
                return ServerResponse.status(HttpStatus.UNAUTHORIZED).body("Authentication error: " + e.getMessage());
            }
        };
    }

    @Bean
    public RouterFunction<ServerResponse> gatewayApiDocs() {
        return route("gateway_api_docs")
                .route(RequestPredicates.path("/v3/api-docs"), HandlerFunctions.http())
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("productServiceCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> productServiceRoute() {
        return route("product_service")
                .route(RequestPredicates.path("/api/product/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8081"))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("productServiceCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> productServiceSwaggerRoute() {
        return route("product_service_swagger")
                .route(RequestPredicates.path("/aggregate/product-service/v3/api-docs"), HandlerFunctions.http())
                .before(setPath("/v3/api-docs")) // ✅ THIS IS THE REAL FIX
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("productServiceSwaggerCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .filter(swaggerTarget("http://localhost:8081"))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> orderServiceRoute() {
        return route("order_service")
                .route(RequestPredicates.path("/api/order/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8082"))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("orderServiceCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> orderServiceSwaggerRoute() {
        return route("order_service_swagger")
                .route(RequestPredicates.path("/aggregate/order-service/v3/api-docs"), HandlerFunctions.http())
                .before(setPath("/v3/api-docs")) // ✅ THIS IS THE REAL FIX
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("orderServiceSwaggerCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .filter(swaggerTarget("http://localhost:8082"))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> inventoryServiceRoute() {
        return route("inventory_service")
                .route(RequestPredicates.path("/api/inventory/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8084"))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("inventoryServiceCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> inventoryServiceSwaggerRoute() {
        return route("inventory_service_swagger")
                .route(RequestPredicates.path("/aggregate/inventory-service/v3/api-docs"), HandlerFunctions.http())
                .before(setPath("/v3/api-docs")) // ✅ THIS IS THE REAL FIX
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("inventoryServiceSwaggerCircuitBreaker", URI.create("forward:/fallbackRoute")))
                .filter(swaggerTarget("http://localhost:8084"))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> fallbackRoute() {
        return route("fallbackRoute")
                .GET("/fallbackRoute", request -> ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).body("Service Unavailable, please try again later"))
                .build();
    }
}