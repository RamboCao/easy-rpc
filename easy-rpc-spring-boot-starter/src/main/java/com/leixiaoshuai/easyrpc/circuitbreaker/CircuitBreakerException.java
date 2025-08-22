package com.leixiaoshuai.easyrpc.circuitbreaker;

/**
 * 熔断器异常
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public class CircuitBreakerException extends RuntimeException {
    
    private final String serviceName;
    private final CircuitBreakerState state;
    
    public CircuitBreakerException(String serviceName, CircuitBreakerState state) {
        super(String.format("Circuit breaker is %s for service: %s", state, serviceName));
        this.serviceName = serviceName;
        this.state = state;
    }
    
    public CircuitBreakerException(String serviceName, CircuitBreakerState state, String message) {
        super(message);
        this.serviceName = serviceName;
        this.state = state;
    }
    
    public String getServiceName() {
        return serviceName;
    }
    
    public CircuitBreakerState getState() {
        return state;
    }
}

