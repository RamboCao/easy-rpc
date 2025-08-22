package com.leixiaoshuai.easyrpc.circuitbreaker;

import com.leixiaoshuai.easyrpc.circuitbreaker.impl.HystrixCircuitBreaker;
import com.leixiaoshuai.easyrpc.circuitbreaker.impl.Resilience4jCircuitBreaker;
import lombok.extern.slf4j.Slf4j;

/**
 * 熔断器工厂
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
public class CircuitBreakerFactory {
    
    /**
     * 创建熔断器实例
     * 
     * @param name 熔断器名称
     * @param type 熔断器类型
     * @param config 熔断器配置
     * @return 熔断器实例
     */
    public static CircuitBreaker create(String name, CircuitBreakerType type, CircuitBreakerConfig config) {
        if (!config.isEnabled()) {
            log.info("Circuit breaker is disabled for service: [{}] ({})",
                    name,
                    String.format("type: %s, enabled: %s", type, "false"));
            return new NoOpCircuitBreaker(name, config);
        }
        
        switch (type) {
            case HYSTRIX:
                log.info("Creating Hystrix circuit breaker for service: [{}] ({})",
                        name,
                        String.format("type: %s, failureRate: %.1f%%, minimumCalls: %d",
                                "HYSTRIX",
                                config.getFailureRateThreshold(),
                                config.getMinimumNumberOfCalls()));
                return new HystrixCircuitBreaker(name, config);
            case RESILIENCE4J:
                log.info("Creating Resilience4j circuit breaker for service: [{}] ({})",
                        name,
                        String.format("type: %s, failureRate: %.1f%%, slidingWindow: %d",
                                "RESILIENCE4J",
                                config.getFailureRateThreshold(),
                                config.getSlidingWindowSize()));
                return new Resilience4jCircuitBreaker(name, config);
            default:
                log.warn("Unknown circuit breaker type: [{}] falling back to Hystrix ({})",
                        type,
                        String.format("fallback: %s, service: %s", "HYSTRIX", name));
                return new HystrixCircuitBreaker(name, config);
        }
    }
    
    /**
     * 空操作熔断器实现，用于禁用熔断功能时
     */
    private static class NoOpCircuitBreaker extends AbstractCircuitBreaker {
        
        public NoOpCircuitBreaker(String name, CircuitBreakerConfig config) {
            super(name, config);
        }
        
        @Override
        protected boolean isCallPermitted() {
            return true;
        }
        
        @Override
        protected void onCallResult(boolean success, long duration) {
            // 空实现
        }
    }
}
