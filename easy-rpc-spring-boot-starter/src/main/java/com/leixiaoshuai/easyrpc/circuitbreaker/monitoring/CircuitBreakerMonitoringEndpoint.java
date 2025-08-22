package com.leixiaoshuai.easyrpc.circuitbreaker.monitoring;

import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreaker;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerManager;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerMetrics;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerState;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 熔断器监控端点
 * 提供熔断器状态查询和管理功能
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Component
@Endpoint(id = "circuit-breakers")
public class CircuitBreakerMonitoringEndpoint {
    
    @Autowired
    private CircuitBreakerManager circuitBreakerManager;
    
    /**
     * 获取所有熔断器状态
     * 
     * @return 熔断器状态信息
     */
    @ReadOperation
    public Map<String, Object> circuitBreakers() {
        Collection<CircuitBreaker> circuitBreakers = circuitBreakerManager.getAllCircuitBreakers();
        
        Map<String, Object> result = new HashMap<>();
        result.put("totalCount", circuitBreakers.size());
        result.put("circuitBreakers", circuitBreakers.stream()
            .map(this::mapToCircuitBreakerInfo)
            .collect(Collectors.toList()));
        
        return result;
    }
    
    /**
     * 获取指定服务的熔断器状态
     * 
     * @param serviceName 服务名称
     * @return 熔断器状态信息
     */
    @ReadOperation
    public CircuitBreakerInfo circuitBreaker(String serviceName) {
        CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker(serviceName);
        if (circuitBreaker == null) {
            return null;
        }
        return mapToCircuitBreakerInfo(circuitBreaker);
    }
    
    /**
     * 重置指定服务的熔断器
     * 
     * @param serviceName 服务名称
     * @return 操作结果
     */
    @WriteOperation
    public Map<String, Object> resetCircuitBreaker(String serviceName) {
        Map<String, Object> result = new HashMap<>();
        
        CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker(serviceName);
        if (circuitBreaker == null) {
            result.put("success", false);
            result.put("message", "Circuit breaker not found for service: " + serviceName);
        } else {
            circuitBreaker.reset();
            result.put("success", true);
            result.put("message", "Circuit breaker reset successfully for service: " + serviceName);
        }
        
        return result;
    }
    
    /**
     * 重置所有熔断器
     * 
     * @return 操作结果
     */
    @WriteOperation
    public Map<String, Object> resetAllCircuitBreakers() {
        circuitBreakerManager.resetAllCircuitBreakers();
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "All circuit breakers reset successfully");
        
        return result;
    }
    
    /**
     * 手动转换熔断器状态
     * 
     * @param serviceName 服务名称
     * @param state 目标状态
     * @return 操作结果
     */
    @WriteOperation
    public Map<String, Object> transitionState(String serviceName, String state) {
        Map<String, Object> result = new HashMap<>();
        
        CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker(serviceName);
        if (circuitBreaker == null) {
            result.put("success", false);
            result.put("message", "Circuit breaker not found for service: " + serviceName);
            return result;
        }
        
        try {
            CircuitBreakerState targetState = CircuitBreakerState.valueOf(state.toUpperCase());
            circuitBreaker.transitionToState(targetState);
            result.put("success", true);
            result.put("message", String.format("Circuit breaker for service %s transitioned to %s", serviceName, targetState));
        } catch (IllegalArgumentException e) {
            result.put("success", false);
            result.put("message", "Invalid state: " + state + ". Valid states are: CLOSED, OPEN, HALF_OPEN");
        }
        
        return result;
    }
    
    /**
     * 将熔断器转换为信息对象
     * 
     * @param circuitBreaker 熔断器
     * @return 熔断器信息
     */
    private CircuitBreakerInfo mapToCircuitBreakerInfo(CircuitBreaker circuitBreaker) {
        CircuitBreakerMetrics metrics = circuitBreaker.getMetrics();
        
        CircuitBreakerInfo info = new CircuitBreakerInfo();
        info.setName(circuitBreaker.getName());
        info.setState(circuitBreaker.getState().name());
        info.setConfig(circuitBreaker.getConfig());
        
        // 设置指标
        info.setTotalCalls(metrics.getNumberOfCalls());
        info.setSuccessfulCalls(metrics.getNumberOfSuccessfulCalls());
        info.setFailedCalls(metrics.getNumberOfFailedCalls());
        info.setSlowCalls(metrics.getNumberOfSlowCalls());
        info.setNotPermittedCalls(metrics.getNumberOfNotPermittedCalls());
        info.setFailureRate(metrics.getFailureRate());
        info.setSlowCallRate(metrics.getSlowCallRate());
        info.setAverageResponseTime(metrics.getAverageResponseTime());
        
        return info;
    }
    
    /**
     * 熔断器信息 DTO
     */
    @Data
    public static class CircuitBreakerInfo {
        private String name;
        private String state;
        private Object config;
        private long totalCalls;
        private long successfulCalls;
        private long failedCalls;
        private long slowCalls;
        private long notPermittedCalls;
        private float failureRate;
        private float slowCallRate;
        private long averageResponseTime;
    }
}

