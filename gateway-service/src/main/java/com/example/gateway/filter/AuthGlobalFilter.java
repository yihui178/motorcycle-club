package com.example.gateway.filter;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.List;
/**
 * 网关全局认证过滤器
 * 统一验证 JWT Token，将用户信息传递给下游服务
 */
@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String jwtSecret;

    // 白名单：不需要认证的路径
    private static final List<String> WHITE_LIST = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/verifyCaptcha",
            "/api/auth/refreshToken",
            "/api/captcha"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        log.debug("🌐 Gateway 收到请求: {} {}", request.getMethod(), path);

        // 白名单直接放行
        if (isWhiteList(path)) {
            log.debug("✅ 白名单放行: {}", path);
            return chain.filter(exchange);
        }

        // 提取 Token（支持 Header 和 Query 参数）
        String token = extractToken(request);

        if (token == null || token.isEmpty()) {
            log.warn("❌ Token 缺失: path={}", path);
            return unauthorized(exchange.getResponse(), "未登录或 Token 失效");
        }

        try {
            // 验证并解析 Token
            Claims claims = parseToken(token);

            // 提取用户信息
            Long userId = claims.get("userId", Long.class);
            String username = claims.getSubject();
            String type = claims.get("type", String.class);

            // 验证 Token 类型
            if (!"access".equals(type)) {
                log.warn("❌ Token 类型错误: type={}", type);
                return unauthorized(exchange.getResponse(), "Token 类型错误");
            }

            // 将用户信息添加到请求头，传递给下游服务
            ServerHttpRequest modifiedRequest = request.mutate()
                    .header("X-User-Id", String.valueOf(userId))
                    .header("X-Username", username)
                    .build();

            log.debug("✅ JWT 验证通过: userId={}, username={}, path={}", userId, username, path);

            return chain.filter(exchange.mutate().request(modifiedRequest).build());

        } catch (Exception e) {
            log.error("❌ Token 验证失败: path={}, error={}", path, e.getMessage());
            return unauthorized(exchange.getResponse(), "Token 无效或已过期");
        }
    }

    @Override
    public int getOrder() {
        return -100; // 优先级最高
    }

    /**
     * 检查是否为白名单路径
     */
    private boolean isWhiteList(String path) {
        return WHITE_LIST.stream().anyMatch(path::startsWith);
    }

    /**
     * 从请求中提取 Token（支持 Header 和 Query 参数）
     */
    private String extractToken(ServerHttpRequest request) {
        // 1. 优先从 Authorization header 获取
        List<String> headers = request.getHeaders().get("Authorization");
        if (headers != null && !headers.isEmpty()) {
            String authHeader = headers.get(0);
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                return authHeader.substring(7);
            }
        }

        // 2. 从 query 参数获取（用于 SSE 等场景）
        List<String> tokenParams = request.getQueryParams().get("token");
        if (tokenParams != null && !tokenParams.isEmpty()) {
            return tokenParams.get(0);
        }

        return null;
    }

    /**
     * 解析 Token
     */
    private Claims parseToken(String token) {
        Key key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 返回 401 错误响应
     */
    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");

        String body = String.format("{\"code\":401,\"message\":\"%s\"}", message);
        return response.writeWith(Mono.just(
                response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8))
        ));
    }
}