// common-lib/src/main/java/com/example/common/aspect/RateLimitAspect.java
package com.example.common.annotation;

import com.example.common.annotation.RateLimit;
import com.example.common.utils.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.TimeUnit;

/**
 * 限流切面
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final StringRedisTemplate redisTemplate;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint point, RateLimit rateLimit) throws Throwable {
        // 获取请求
        ServletRequestAttributes attributes = (ServletRequestAttributes)
                RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return point.proceed();
        }

        HttpServletRequest request = attributes.getRequest();

        // 获取用户 ID（如果没登录用 IP）
        Long userId = RequestUtils.getCurrentUserIdSafely(request);
        String identifier = userId != null ? String.valueOf(userId) : getIpAddress(request);

        // 生成限流 key
        String methodName = point.getSignature().getName();
        String key = "rate_limit:" +
                (rateLimit.key().isEmpty() ? methodName : rateLimit.key()) +
                ":" + identifier;

        // 获取当前计数
        String countStr = redisTemplate.opsForValue().get(key);
        int count = countStr == null ? 0 : Integer.parseInt(countStr);

        // 判断是否超限
        if (count >= rateLimit.count()) {
            log.warn("[RateLimit] 触发限流: key={}, count={}", key, count);
            throw new RuntimeException("操作过于频繁，请稍后再试");
        }

        // 增加计数
        redisTemplate.opsForValue().increment(key);
        if (count == 0) {
            // 第一次请求，设置过期时间
            redisTemplate.expire(key, rateLimit.time(), TimeUnit.SECONDS);
        }

        return point.proceed();
    }

    /**
     * 获取 IP 地址
     */
    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}