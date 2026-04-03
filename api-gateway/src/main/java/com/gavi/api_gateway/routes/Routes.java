package com.gavi.api_gateway.routes;

import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions;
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

    private HandlerFilterFunction<ServerResponse, ServerResponse> secureRoute() {
        return (request, next) -> {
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
    public RouterFunction<ServerResponse> productServiceRoute() {
        return GatewayRouterFunctions.route("product_service")
                .route(RequestPredicates.path("/api/product/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8081"))
                .filter(secureRoute())
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> orderServiceRoute() {
        return GatewayRouterFunctions.route("order_service")
                .route(RequestPredicates.path("/api/order/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8082"))
                .filter(secureRoute())
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> inventoryServiceRoute() {
        return GatewayRouterFunctions.route("inventory_service")
                .route(RequestPredicates.path("/api/inventory/**"), HandlerFunctions.http())
                .filter(routeTarget("http://localhost:8084"))
                .filter(secureRoute())
                .build();
    }

}
