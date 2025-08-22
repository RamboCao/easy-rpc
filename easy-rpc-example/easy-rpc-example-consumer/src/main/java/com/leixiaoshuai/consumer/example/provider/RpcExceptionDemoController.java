package com.leixiaoshuai.consumer.example.provider;

import com.leixiaoshuai.easyrpc.annotation.ServiceReference;
import com.leixiaoshuai.easyrpc.example.provider.api.HelloService;
import com.leixiaoshuai.easyrpc.exception.CircuitBreakerException;
import com.leixiaoshuai.easyrpc.exception.RateLimitException;
import com.leixiaoshuai.easyrpc.exception.RetryExhaustedException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * RPC 异常处理演示控制器
 * 展示各种异常场景和处理策略
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@RestController
@RequestMapping("/rpc-exception-demo")
public class RpcExceptionDemoController {

    @ServiceReference
    private HelloService helloService;

    private final ExecutorService executor = Executors.newFixedThreadPool(50);
    private final AtomicInteger requestCounter = new AtomicInteger(0);

    /**
     * 正常 RPC 调用示例
     */
    @ResponseBody
    @GetMapping("/normal-call/{userId}")
    public Map<String, Object> normalCall(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        long startTime = System.currentTimeMillis();
        
        try {
            String user = helloService.sayHello(userId);
            result.put("success", true);
            result.put("result", user);
            result.put("exceptionType", "none");
            
        } catch (RateLimitException e) {
            result.put("success", false);
            result.put("exceptionType", "RateLimitException");
            result.put("exceptionMessage", e.getFriendlyMessage());
            result.put("serviceName", e.getServiceName());
            result.put("limitType", e.getLimitType());
            result.put("limitValue", e.getLimitValue());
            log.warn("Rate limit exceeded", e);
        } catch (CircuitBreakerException e) {
            result.put("success", false);
            result.put("exceptionType", "CircuitBreakerException");
            result.put("exceptionMessage", e.getFriendlyMessage());
            result.put("serviceName", e.getServiceName());
            result.put("state", e.getState());
            result.put("failureRate", String.format("%.2f%%", e.getFailureRate() * 100));
            log.warn("Circuit breaker open", e);
        } catch (RetryExhaustedException e) {
            result.put("success", false);
            result.put("exceptionType", "RetryExhaustedException");
            result.put("exceptionMessage", e.getFriendlyMessage());
            result.put("serviceName", e.getServiceName());
            result.put("attempts", e.getActualAttempts() + "/" + e.getMaxAttempts());
            result.put("rootCause", e.getRootCauseType());
            log.error("Retry exhausted", e);
        } catch (Exception e) {
            result.put("success", false);
            result.put("exceptionType", e.getClass().getSimpleName());
            result.put("exceptionMessage", e.getMessage());
            log.error("Normal call failed", e);
        }
        
        result.put("duration", (System.currentTimeMillis() - startTime) + "ms");
        result.put("requestId", requestCounter.incrementAndGet());
        return result;
    }

    /**
     * 触发限流异常 - 快速发送大量请求
     */
    @GetMapping("/trigger-rate-limit")
    public Map<String, Object> triggerRateLimit(@RequestParam(defaultValue = "200") int requestCount) {
        log.info("Triggering rate limit with {} requests", requestCount);
        
        Map<String, Object> summary = new HashMap<>();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rateLimitCount = new AtomicInteger(0);
        AtomicInteger otherExceptionCount = new AtomicInteger(0);
        
        long startTime = System.currentTimeMillis();
        
        // 并发发送大量请求
        CompletableFuture<Void>[] futures = new CompletableFuture[requestCount];
        
        for (int i = 0; i < requestCount; i++) {
            final int requestId = i;
            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    String result = helloService.sayHello("user-" + requestId);
                    successCount.incrementAndGet();
                    
                } catch (RateLimitException e) {
                    // 新的限流异常
                    rateLimitCount.incrementAndGet();
                    log.debug("Request {} rate limited: {}", requestId, e.getFriendlyMessage());
                    
                } catch (RequestNotPermitted e) {
                    // 原始Resilience4j限流异常（兼容）
                    rateLimitCount.incrementAndGet();
                    log.debug("Request {} rate limited: {}", requestId, e.getMessage());
                    
                } catch (Exception e) {
                    // 其他异常
                    otherExceptionCount.incrementAndGet();
                    log.debug("Request {} failed with: {}", requestId, e.getClass().getSimpleName());
                }
            }, executor);
        }
        
        // 等待所有请求完成
        CompletableFuture.allOf(futures).join();
        
        long duration = System.currentTimeMillis() - startTime;
        
        summary.put("totalRequests", requestCount);
        summary.put("successCount", successCount.get());
        summary.put("rateLimitCount", rateLimitCount.get());
        summary.put("otherExceptionCount", otherExceptionCount.get());
        summary.put("duration", duration + "ms");
        summary.put("qps", String.format("%.2f", requestCount * 1000.0 / duration));
        summary.put("rateLimitRate", String.format("%.2f%%", rateLimitCount.get() * 100.0 / requestCount));
        
        log.info("Rate limit test completed: {}", summary);
        return summary;
    }

    /**
     * 触发熔断异常 - 持续发送请求直到熔断器开启
     */
    @GetMapping("/trigger-circuit-breaker")
    public Map<String, Object> triggerCircuitBreaker(@RequestParam(defaultValue = "30") int durationSeconds) {
        log.info("Triggering circuit breaker for {} seconds", durationSeconds);
        
        Map<String, Object> summary = new HashMap<>();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger circuitBreakerCount = new AtomicInteger(0);
        AtomicInteger rateLimitCount = new AtomicInteger(0);
        AtomicInteger otherExceptionCount = new AtomicInteger(0);
        AtomicInteger totalRequests = new AtomicInteger(0);
        
        long startTime = System.currentTimeMillis();
        long endTime = startTime + durationSeconds * 1000L;
        
        // 持续发送请求
        while (System.currentTimeMillis() < endTime) {
            CompletableFuture.runAsync(() -> {
                int requestId = totalRequests.incrementAndGet();
                try {
                    String result = helloService.sayHello("user-" + requestId);
                    successCount.incrementAndGet();
                    
                } catch (CircuitBreakerException e) {
                    // 新的熔断异常
                    circuitBreakerCount.incrementAndGet();
                    log.debug("Request {} circuit breaker open: {}", requestId, e.getFriendlyMessage());
                    
                } catch (CallNotPermittedException e) {
                    // 原始Resilience4j熔断异常（兼容）
                    circuitBreakerCount.incrementAndGet();
                    log.debug("Request {} circuit breaker open: {}", requestId, e.getMessage());
                    
                } catch (RateLimitException e) {
                    // 新的限流异常
                    rateLimitCount.incrementAndGet();
                    log.debug("Request {} rate limited: {}", requestId, e.getFriendlyMessage());
                    
                } catch (RequestNotPermitted e) {
                    // 原始Resilience4j限流异常（兼容）
                    rateLimitCount.incrementAndGet();
                    log.debug("Request {} rate limited: {}", requestId, e.getMessage());
                    
                } catch (Exception e) {
                    // 其他异常
                    otherExceptionCount.incrementAndGet();
                    log.debug("Request {} failed with: {}", requestId, e.getClass().getSimpleName());
                }
            }, executor);
            
            // 稍微等待，避免过于密集
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        // 等待最后的请求完成
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        long actualDuration = System.currentTimeMillis() - startTime;
        int total = totalRequests.get();
        
        summary.put("duration", actualDuration + "ms");
        summary.put("totalRequests", total);
        summary.put("successCount", successCount.get());
        summary.put("circuitBreakerCount", circuitBreakerCount.get());
        summary.put("rateLimitCount", rateLimitCount.get());
        summary.put("otherExceptionCount", otherExceptionCount.get());
        summary.put("qps", String.format("%.2f", total * 1000.0 / actualDuration));
        summary.put("successRate", String.format("%.2f%%", successCount.get() * 100.0 / total));
        summary.put("circuitBreakerRate", String.format("%.2f%%", circuitBreakerCount.get() * 100.0 / total));
        
        log.info("Circuit breaker test completed: {}", summary);
        return summary;
    }

    /**
     * 异常处理策略演示 - 带降级处理
     */
    @GetMapping("/exception-handling-demo/{userId}")
    public Map<String, Object> exceptionHandlingDemo(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        long startTime = System.currentTimeMillis();
        
        try {
            String user = getUserWithFallback(userId);
            result.put("success", true);
            result.put("result", user);
            result.put("fallbackUsed", user.contains("fallback"));
            
        } catch (Exception e) {
            result.put("success", false);
            result.put("exceptionType", e.getClass().getSimpleName());
            result.put("exceptionMessage", e.getMessage());
            result.put("fallbackUsed", false);
        }
        
        result.put("duration", (System.currentTimeMillis() - startTime) + "ms");
        return result;
    }

    /**
     * 带降级处理的用户服务调用
     */
    private String getUserWithFallback(String userId) {
        try {
            return helloService.sayHello(userId);
            
        } catch (RateLimitException e) {
            // 新的限流降级：返回基础信息
            log.warn("Rate limit exceeded for user {} [{}], using fallback", userId, e.getFriendlyMessage());
            return String.format("User{id=%s, name=Guest User (rate-limit fallback), status=limited, limitType=%s}", 
                    userId, e.getLimitType());
            
        } catch (RequestNotPermitted e) {
            // 原始限流降级（兼容）：返回基础信息
            log.warn("Rate limit exceeded for user {}, using fallback", userId);
            return String.format("User{id=%s, name=Guest User (rate-limit fallback), status=limited}", userId);
            
        } catch (CircuitBreakerException e) {
            // 新的熔断降级：返回缓存数据
            log.warn("Circuit breaker {} for user {}, using fallback", e.getState(), userId);
            return String.format("User{id=%s, name=Cached User (circuit-breaker fallback), status=degraded, state=%s}", 
                    userId, e.getState());
            
        } catch (CallNotPermittedException e) {
            // 原始熔断降级（兼容）：返回缓存数据
            log.warn("Circuit breaker open for user {}, using fallback", userId);
            return String.format("User{id=%s, name=Cached User (circuit-breaker fallback), status=degraded}", userId);
            
        } catch (RetryExhaustedException e) {
            // 重试耗尽降级：返回错误信息
            log.error("Retry exhausted for user {} [{}], using fallback", userId, e.getFriendlyMessage());
            return String.format("User{id=%s, name=Retry Failed User (retry exhausted), status=failed, attempts=%d/%d, rootCause=%s}", 
                    userId, e.getActualAttempts(), e.getMaxAttempts(), e.getRootCauseType());
            
        } catch (RuntimeException e) {
            // 网络或其他异常：返回默认数据
            log.error("RPC call failed for user {}, using fallback: {}", userId, e.getMessage());
            return String.format("User{id=%s, name=Default User (error fallback), status=unavailable}", userId);
        }
    }

    /**
     * 获取异常统计信息
     */
    @GetMapping("/exception-stats")
    public Map<String, Object> getExceptionStats() {
        Map<String, Object> stats = new HashMap<>();
        
        // 这里可以集成实际的监控指标
        stats.put("totalRequests", requestCounter.get());
        stats.put("timestamp", System.currentTimeMillis());
        stats.put("note", "In production, this would show real exception metrics from monitoring system");
        
        return stats;
    }

    /**
     * 测试新的具体异常类型
     */
    @GetMapping("/test-specific-exceptions/{userId}")
    public Map<String, Object> testSpecificExceptions(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        long startTime = System.currentTimeMillis();
        
        try {
            String user = helloService.sayHello(userId);
            result.put("success", true);
            result.put("result", user);
            result.put("exceptionType", "none");
            
        } catch (RateLimitException e) {
            result.put("success", false);
            result.put("exceptionType", "RateLimitException");
            result.put("specificInfo", Map.of(
                    "serviceName", e.getServiceName(),
                    "limitType", e.getLimitType(),
                    "limitValue", e.getLimitValue(),
                    "friendlyMessage", e.getFriendlyMessage(),
                    "originalMessage", e.getMessage()
            ));
            log.warn("Rate limit exception details: {}", result.get("specificInfo"));
            
        } catch (CircuitBreakerException e) {
            result.put("success", false);
            result.put("exceptionType", "CircuitBreakerException");
            result.put("specificInfo", Map.of(
                    "serviceName", e.getServiceName(),
                    "state", e.getState(),
                    "failureRate", e.getFailureRate(),
                    "slowCallRate", e.getSlowCallRate(),
                    "isOpenState", e.isOpenState(),
                    "isHalfOpenState", e.isHalfOpenState(),
                    "friendlyMessage", e.getFriendlyMessage(),
                    "originalMessage", e.getMessage()
            ));
            log.warn("Circuit breaker exception details: {}", result.get("specificInfo"));
            
        } catch (RetryExhaustedException e) {
            result.put("success", false);
            result.put("exceptionType", "RetryExhaustedException");
            result.put("specificInfo", Map.of(
                    "serviceName", e.getServiceName(),
                    "maxAttempts", e.getMaxAttempts(),
                    "actualAttempts", e.getActualAttempts(),
                    "totalDuration", e.getTotalDuration(),
                    "rootCauseType", e.getRootCauseType(),
                    "friendlyMessage", e.getFriendlyMessage(),
                    "originalMessage", e.getMessage()
            ));
            log.error("Retry exhausted exception details: {}", result.get("specificInfo"));
            
        } catch (Exception e) {
            result.put("success", false);
            result.put("exceptionType", e.getClass().getSimpleName());
            result.put("exceptionMessage", e.getMessage());
            log.error("Other exception", e);
        }
        
        result.put("duration", (System.currentTimeMillis() - startTime) + "ms");
        result.put("requestId", requestCounter.incrementAndGet());
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    /**
     * 重置计数器
     */
    @PostMapping("/reset-counters")
    public Map<String, Object> resetCounters() {
        requestCounter.set(0);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "Counters reset successfully");
        result.put("timestamp", System.currentTimeMillis());
        
        return result;
    }
}



