package com.leixiaoshuai.easyrpc.circuitbreaker;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 熔断器管理器
 * 负责创建、缓存和管理熔断器实例
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@Component
public class CircuitBreakerManager implements DisposableBean {
    
    private final ConcurrentMap<String, CircuitBreaker> circuitBreakers = new ConcurrentHashMap<>();
    
    /**
     * 获取或创建熔断器实例
     * 
     * @param serviceName 服务名称
     * @param type 熔断器类型
     * @param config 熔断器配置
     * @return 熔断器实例
     */
    public CircuitBreaker getOrCreate(String serviceName, CircuitBreakerType type, CircuitBreakerConfig config) {
        return circuitBreakers.computeIfAbsent(serviceName, name -> {
            log.info("Creating circuit breaker for service: [{}] ({})",
                    name,
                    String.format("type: %s, enabled: %s", type, config.isEnabled()));
            return CircuitBreakerFactory.create(name, type, config);
        });
    }
    
    /**
     * 获取指定服务的熔断器
     * 
     * @param serviceName 服务名称
     * @return 熔断器实例，如果不存在则返回 null
     */
    public CircuitBreaker getCircuitBreaker(String serviceName) {
        return circuitBreakers.get(serviceName);
    }
    
    /**
     * 获取所有熔断器
     * 
     * @return 所有熔断器实例
     */
    public Collection<CircuitBreaker> getAllCircuitBreakers() {
        return circuitBreakers.values();
    }
    
    /**
     * 移除指定服务的熔断器
     * 
     * @param serviceName 服务名称
     * @return 被移除的熔断器实例
     */
    public CircuitBreaker removeCircuitBreaker(String serviceName) {
        CircuitBreaker circuitBreaker = circuitBreakers.remove(serviceName);
        if (circuitBreaker != null) {
            log.info("Removed circuit breaker for service: [{}] ({})",
                    serviceName,
                    String.format("state: %s, type: %s",
                            circuitBreaker.getState(),
                            circuitBreaker.getClass().getSimpleName()));
        }
        return circuitBreaker;
    }
    
    /**
     * 重置指定服务的熔断器
     * 
     * @param serviceName 服务名称
     */
    public void resetCircuitBreaker(String serviceName) {
        CircuitBreaker circuitBreaker = circuitBreakers.get(serviceName);
        if (circuitBreaker != null) {
            circuitBreaker.reset();
            log.info("Reset circuit breaker for service: [{}] ({})",
                    serviceName,
                    String.format("state: %s, metrics: cleared", "CLOSED"));
        }
    }
    
    /**
     * 重置所有熔断器
     */
    public void resetAllCircuitBreakers() {
        circuitBreakers.values().forEach(CircuitBreaker::reset);
        log.info("Reset all circuit breakers ({})",
                String.format("count: %d, state: %s", circuitBreakers.size(), "CLOSED"));
    }
    
    /**
     * 清空所有熔断器
     */
    public void clear() {
        circuitBreakers.clear();
        log.info("Cleared all circuit breakers ({})",
                String.format("count: %d, operation: %s", circuitBreakers.size(), "removed"));
    }
    
    @Override
    public void destroy() throws Exception {
        log.info("Destroying circuit breaker manager ({})",
                String.format("activeCircuitBreakers: %d, operation: %s", circuitBreakers.size(), "cleanup"));
        clear();
    }
}
