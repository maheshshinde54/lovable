package com.distributed.lovable.api_gateway.filter;

import com.distributed.lovable.api_gateway.config.SecurityProperties;
import com.distributed.lovable.api_gateway.error.ApiError;
import com.distributed.lovable.api_gateway.service.JwtGatewayService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;


@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayJtwAuthFilter implements GlobalFilter, Ordered {

    private final SecurityProperties securityProperties;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final JwtGatewayService jwtGatewayService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI()
                             .getPath();

        boolean isPublic = securityProperties.getPublicRoutes()
                                             .stream()
                                             .anyMatch(pattern -> pathMatcher.match(pattern, path));

        if (isPublic) {
            log.info("Public route, continue : {}", path);
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders()
                                   .getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.error("Missing or invalidate Authorization header for path: {}", path);
            exchange.getResponse()
                    .setStatusCode(HttpStatus.UNAUTHORIZED);
            return sendErrorResponse(exchange, HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }

        /*
        token will look like this: "Bearer fjkawjwwfwgew"
        after substring at 7 "fjkawjwwfwgew"
        */
        String token = authHeader.substring(7);

        try {
            jwtGatewayService.validateToken(token);
            log.info("Jwt token is valid for path : {}", path);

        } catch (Exception exception) {
            log.error("JWT token is not valid for path : {} with exception {}", path,exception.getMessage());
            return sendErrorResponse(exchange, HttpStatus.UNAUTHORIZED, exception.getMessage());

        }


        return chain.filter(exchange);
    }

    private Mono<Void> sendErrorResponse(ServerWebExchange exchange, HttpStatus httpStatus, String message) {
        exchange.getResponse()
                .setStatusCode(httpStatus);
        exchange.getResponse()
                .getHeaders()
                .add("Content-Type", "application/json");
        ApiError apiError = new ApiError(httpStatus, message);

        try {
            byte[] bytes = objectMapper.writeValueAsBytes(apiError);
            DataBuffer buffer = exchange.getResponse()
                                        .bufferFactory()
                                        .wrap(bytes);
            return exchange.getResponse()
                           .writeWith(Mono.just(buffer));
        } catch (Exception exception) {
            log.error("Error serializing gateway error response", exception);
            return exchange.getResponse()
                           .setComplete();
        }
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
