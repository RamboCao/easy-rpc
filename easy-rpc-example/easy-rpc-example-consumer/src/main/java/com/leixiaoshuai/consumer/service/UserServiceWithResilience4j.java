package com.leixiaoshuai.consumer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 使用 Resilience4j 的服务示例
 * 这是一个开箱即用的限流和熔断器实现，无需自己写代码
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@Service
public class UserServiceWithResilience4j {

    /**
     * 使用限流器 - 每秒最多10个请求
     */
    @RateLimiter(name = "user-service", fallbackMethod = "rateLimiterFallback")
    public String getUserWithRateLimit(String userId) {
        log.info("Getting user: {}", userId);
        // 模拟调用远程服务
        return "User: " + userId;
    }

    /**
     * 使用熔断器 - 自动熔断保护
     */
    @CircuitBreaker(name = "user-service", fallbackMethod = "circuitBreakerFallback")
    public String getUserWithCircuitBreaker(String userId) {
        log.info("Getting user with circuit breaker: {}", userId);
        
        // 模拟可能失败的远程调用
        if (Math.random() > 0.7) {
            throw new RuntimeException("Service temporarily unavailable");
        }
        
        return "User: " + userId;
    }

    /**
     * 使用重试机制 - 自动重试
     */
    @Retry(name = "user-service", fallbackMethod = "retryFallback")
    public String getUserWithRetry(String userId) {
        log.info("Getting user with retry: {}", userId);
        
        // 模拟可能失败的调用
        if (Math.random() > 0.5) {
            throw new RuntimeException("Temporary network error");
        }
        
        return "User: " + userId;
    }

    /**
     * 组合使用：限流 + 熔断 + 重试
     */
    @RateLimiter(name = "user-service")
    @CircuitBreaker(name = "user-service")
    @Retry(name = "user-service", fallbackMethod = "combinedFallback")
    public String getUserWithAllProtections(String userId) {
        log.info("Getting user with all protections: {}", userId);
        
        // 模拟远程服务调用
        if (Math.random() > 0.6) {
            throw new RuntimeException("Service error");
        }
        
        return "Protected User: " + userId;
    }

    // ==================== Fallback 方法 ====================

    /**
     * 限流器降级方法
     */
    public String rateLimiterFallback(String userId, Exception ex) {
        log.warn("Rate limiter activated for user: {}, error: {}", userId, ex.getMessage());
        return "Rate limit exceeded, please try again later";
    }

    /**
     * 熔断器降级方法
     */
    public String circuitBreakerFallback(String userId, Exception ex) {
        log.warn("Circuit breaker activated for user: {}, error: {}", userId, ex.getMessage());
        return "Service temporarily unavailable, using cached data for user: " + userId;
    }

    /**
     * 重试降级方法
     */
    public String retryFallback(String userId, Exception ex) {
        log.warn("Retry exhausted for user: {}, error: {}", userId, ex.getMessage());
        return "Unable to get user after retries: " + userId;
    }

    /**
     * 组合保护降级方法
     */
    public String combinedFallback(String userId, Exception ex) {
        log.warn("All protections activated for user: {}, error: {}", userId, ex.getMessage());
        return "Service protected - using fallback data for user: " + userId;
    }
}



