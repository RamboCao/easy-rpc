package com.leixiaoshuai.easyrpc.resilience4j;

import com.leixiaoshuai.easyrpc.exception.CircuitBreakerException;
import com.leixiaoshuai.easyrpc.exception.RateLimitException;
import com.leixiaoshuai.easyrpc.exception.RetryExhaustedException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.helpers.BasicMarker;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * RPC Resilience4j 管理器
 * 为 RPC 调用提供限流、熔断、重试等保护机制
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@Component
public class RpcResilience4jManager {

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RateLimiterRegistry rateLimiterRegistry;
    private final RetryRegistry retryRegistry;
    
    // 缓存已创建的实例，避免重复创建
    private final ConcurrentHashMap<String, CircuitBreaker> circuitBreakerCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, RateLimiter> rateLimiterCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Retry> retryCache = new ConcurrentHashMap<>();

    public RpcResilience4jManager() {
        // 创建默认的注册中心
        this.circuitBreakerRegistry = CircuitBreakerRegistry.ofDefaults();
        this.rateLimiterRegistry = RateLimiterRegistry.ofDefaults();
        this.retryRegistry = RetryRegistry.ofDefaults();
        
        log.info("RPC Resilience4j Manager initialized ({})",
                String.format("components: %s", "rate-limiter, circuit-breaker, retry"));
    }

    /**
     * 获取或创建熔断器
     */
    public CircuitBreaker getOrCreateCircuitBreaker(String serviceName, RpcResilience4jConfig config) {
        return circuitBreakerCache.computeIfAbsent(serviceName, name -> {
            CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                    .failureRateThreshold(config.getCircuitBreakerFailureRateThreshold())
                    .slidingWindowSize(config.getCircuitBreakerSlidingWindowSize())
                    .minimumNumberOfCalls(config.getCircuitBreakerMinimumNumberOfCalls())
                    .waitDurationInOpenState(Duration.ofMillis(config.getCircuitBreakerWaitDurationInOpenState()))
                    .permittedNumberOfCallsInHalfOpenState(config.getCircuitBreakerPermittedNumberOfCallsInHalfOpenState())
                    .slowCallDurationThreshold(Duration.ofMillis(config.getCircuitBreakerSlowCallDurationThreshold()))
                    .slowCallRateThreshold(config.getCircuitBreakerSlowCallRateThreshold())
                    .build();
            
            CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name, cbConfig);
            
            // 添加事件监听器
            circuitBreaker.getEventPublisher().onStateTransition(event -> 
                log.info("RPC CircuitBreaker [{}] state transition ({})",
                        name,
                        String.format("from: %s to: %s",
                                event.getStateTransition().getFromState(),
                                event.getStateTransition().getToState())));
            
            circuitBreaker.getEventPublisher().onCallNotPermitted(event -> 
                log.warn("RPC CircuitBreaker [{}] call not permitted ({})",
                        name,
                        String.format("reason: %s", "circuit breaker is open")));
            
            log.info("Created CircuitBreaker for RPC service: [{}] ({})",
                    name,
                    String.format("failureRate: %.1f%%, slidingWindow: %d, minCalls: %d, waitDuration: %dms",
                            config.getCircuitBreakerFailureRateThreshold(),
                            config.getCircuitBreakerSlidingWindowSize(),
                            config.getCircuitBreakerMinimumNumberOfCalls(),
                            config.getCircuitBreakerWaitDurationInOpenState()));
            return circuitBreaker;
        });
    }

    /**
     * 获取或创建限流器
     */
    public RateLimiter getOrCreateRateLimiter(String serviceName, RpcResilience4jConfig config) {
        return rateLimiterCache.computeIfAbsent(serviceName, name -> {
            RateLimiterConfig rlConfig = RateLimiterConfig.custom()
                    .limitForPeriod(config.getRateLimiterLimitForPeriod())
                    .limitRefreshPeriod(Duration.ofMillis(config.getRateLimiterLimitRefreshPeriod()))
                    .timeoutDuration(Duration.ofMillis(config.getRateLimiterTimeoutDuration()))
                    .build();
            
            RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(name, rlConfig);
            
            // 添加事件监听器
            rateLimiter.getEventPublisher().onSuccess(event -> 
                log.debug("RPC RateLimiter [{}] permission acquired ({})",
                        name,
                        String.format("status: %s", "success")));
            
            rateLimiter.getEventPublisher().onFailure(event -> 
                log.warn("RPC RateLimiter [{}] permission acquisition failed ({})",
                        name,
                        String.format("reason: %s", "rate limit exceeded")));
            
            log.info("Created RateLimiter for RPC service: [{}] ({})",
                    name,
                    String.format("limit: %d/%dms, timeout: %dms",
                            config.getRateLimiterLimitForPeriod(),
                            config.getRateLimiterLimitRefreshPeriod(),
                            config.getRateLimiterTimeoutDuration()));
            return rateLimiter;
        });
    }

    /**
     * 获取或创建重试器
     */
    public Retry getOrCreateRetry(String serviceName, RpcResilience4jConfig config) {
        return retryCache.computeIfAbsent(serviceName, name -> {
            RetryConfig retryConfig = RetryConfig.custom()
                    .maxAttempts(config.getRetryMaxAttempts())
                    .waitDuration(Duration.ofMillis(config.getRetryWaitDuration()))
                    .retryOnException(throwable -> {
                        // 定义哪些异常需要重试
                        return throwable instanceof RuntimeException || 
                               throwable instanceof InterruptedException;
                    })
                    .build();
            
            Retry retry = retryRegistry.retry(name, retryConfig);
            
            // 添加事件监听器
            retry.getEventPublisher().onRetry(event -> 
                log.warn("RPC Retry [{}] attempt failed ({})",
                        name,
                        String.format("attempt: %d, error: %s",
                                event.getNumberOfRetryAttempts(),
                                event.getLastThrowable().getMessage())));
            
            retry.getEventPublisher().onSuccess(event -> 
                log.info("RPC Retry [{}] succeeded ({})",
                        name,
                        String.format("attempts: %d", event.getNumberOfRetryAttempts())));

            log.info("Created Retry for RPC service: [{}] ({})",
                    name,
                    String.format("maxAttempts: %d, waitDuration: %dms",
                            config.getRetryMaxAttempts(),
                            config.getRetryWaitDuration()));
            return retry;
        });
    }

    /**
     * 执行带有完整保护的 RPC 调用
     */
    public <T> T executeProtectedCall(String serviceName, RpcResilience4jConfig config, Supplier<T> supplier) {
        // 获取保护组件
        RateLimiter rateLimiter = getOrCreateRateLimiter(serviceName, config);
        CircuitBreaker circuitBreaker = getOrCreateCircuitBreaker(serviceName, config);
        Retry retry = getOrCreateRetry(serviceName, config);

         // ：限流 -> 熔断 -> 重试 -> 实际调用
        if (config.isRetryEnabled()) {
            supplier = Retry.decorateSupplier(retry, supplier);
        }
        
        if (config.isCircuitBreakerEnabled()) {
            supplier = CircuitBreaker.decorateSupplier(circuitBreaker, supplier);
        }
        
        if (config.isRateLimiterEnabled()) {
            supplier = RateLimiter.decorateSupplier(rateLimiter, supplier);
        }

        try {
            T result = supplier.get();
            log.debug("RPC call to [{}] succeeded ({})",
                    serviceName,
                    String.format("status: %s", "completed"));
            return result;
        } catch (RequestNotPermitted e) {
            // 限流异常
            log.warn("RPC call to [{}] rate limited: {}", serviceName, e.getMessage());
            throw new RateLimitException(serviceName, "rate_limit", 
                    config.getRateLimiterLimitForPeriod(), 
                    "Rate limit exceeded for service: " + serviceName, e);
        } catch (CallNotPermittedException e) {
            // 熔断异常
            log.warn("RPC call to [{}] circuit breaker open: {}", serviceName, e.getMessage());
            CircuitBreaker cb = circuitBreakerCache.get(serviceName);
            double failureRate = cb != null ? cb.getMetrics().getFailureRate() : 0.0;
            double slowCallRate = cb != null ? cb.getMetrics().getSlowCallRate() : 0.0;
            throw new CircuitBreakerException(serviceName, 
                    cb != null ? cb.getState().toString() : "UNKNOWN",
                    failureRate, slowCallRate);
        } catch (Exception e) {
            // 检查是否为重试耗尽异常
            if (isRetryExhaustedException(e)) {
                log.error("RPC call to [{}] retry exhausted: {}", serviceName, e.getMessage());
                throw new RetryExhaustedException(serviceName, config.getRetryMaxAttempts(), 
                        "Retry exhausted for service: " + serviceName, e);
            }
            
            // 其他异常
            log.error("RPC call to [{}] failed after all protection mechanisms ({})",
                    serviceName,
                    String.format("error: %s", e.getMessage()));
            throw new RuntimeException("RPC call failed: " + e.getMessage(), e);
        }
    }

    /**
     * 检查异常是否为重试耗尽导致的
     */
    private boolean isRetryExhaustedException(Exception e) {
        // 检查异常堆栈中是否包含重试相关的异常
        Throwable cause = e;
        while (cause != null) {
            String className = cause.getClass().getName();
            if (className.contains("retry") || className.contains("Retry")) {
                return true;
            }
            // 检查异常消息是否包含重试相关关键词
            String message = cause.getMessage();
            if (message != null && (message.contains("retry") || message.contains("attempts"))) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    /**
     * 获取熔断器状态信息
     */
    public String getCircuitBreakerStatus(String serviceName) {
        CircuitBreaker circuitBreaker = circuitBreakerCache.get(serviceName);
        if (circuitBreaker == null) {
            return "NOT_CREATED";
        }
        return circuitBreaker.getState().toString();
    }

    /**
     * 获取限流器状态信息
     */
    public String getRateLimiterStatus(String serviceName) {
        RateLimiter rateLimiter = rateLimiterCache.get(serviceName);
        if (rateLimiter == null) {
            return "NOT_CREATED";
        }
        return String.format("Available: %d, Waiting: %d", 
            rateLimiter.getMetrics().getAvailablePermissions(),
            rateLimiter.getMetrics().getNumberOfWaitingThreads());
    }

    /**
     * 重置熔断器状态
     */
    public void resetCircuitBreaker(String serviceName) {
        CircuitBreaker circuitBreaker = circuitBreakerCache.get(serviceName);
        if (circuitBreaker != null) {
            circuitBreaker.reset();
            log.info("Reset CircuitBreaker for RPC service: [{}] ({})",
                    serviceName,
                    String.format("state: %s", "CLOSED"));
        }
    }

    /**
     * 清理缓存（用于测试或配置更新）
     */
    public void clearCache() {
        circuitBreakerCache.clear();
        rateLimiterCache.clear();
        retryCache.clear();
        log.info("Cleared all RPC Resilience4j caches ({})",
                String.format("components: %d circuit-breakers, %d rate-limiters, %d retries",
                        circuitBreakerCache.size(),
                        rateLimiterCache.size(),
                        retryCache.size()));
    }
}

