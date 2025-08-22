package com.leixiaoshuai.easyrpc.exception;

/**
 * 熔断器异常
 * 当熔断器处于开启状态拒绝请求时抛出
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public class CircuitBreakerException extends RuntimeException {
    
    private final String serviceName;
    private final String state; // "OPEN", "HALF_OPEN", "CLOSED"
    private final double failureRate;
    private final double slowCallRate;
    
    public CircuitBreakerException(String serviceName, String state, double failureRate, double slowCallRate) {
        super(String.format("Circuit breaker is %s for service [%s]: failure rate %.2f%%, slow call rate %.2f%%", 
                state, serviceName, failureRate * 100, slowCallRate * 100));
        this.serviceName = serviceName;
        this.state = state;
        this.failureRate = failureRate;
        this.slowCallRate = slowCallRate;
    }
    
    public CircuitBreakerException(String serviceName, String state, String message) {
        super(message);
        this.serviceName = serviceName;
        this.state = state;
        this.failureRate = -1;
        this.slowCallRate = -1;
    }
    
    public CircuitBreakerException(String serviceName, String state, String message, Throwable cause) {
        super(message, cause);
        this.serviceName = serviceName;
        this.state = state;
        this.failureRate = -1;
        this.slowCallRate = -1;
    }
    
    public String getServiceName() {
        return serviceName;
    }
    
    public String getState() {
        return state;
    }
    
    public double getFailureRate() {
        return failureRate;
    }
    
    public double getSlowCallRate() {
        return slowCallRate;
    }
    
    /**
     * 获取人性化的错误描述
     */
    public String getFriendlyMessage() {
        switch (state) {
            case "OPEN":
                return String.format("服务 [%s] 熔断器已开启，暂时拒绝所有请求。失败率: %.1f%%", 
                        serviceName, failureRate * 100);
            case "HALF_OPEN":
                return String.format("服务 [%s] 熔断器处于半开状态，正在测试服务恢复情况", serviceName);
            default:
                return String.format("服务 [%s] 熔断器状态异常: %s", serviceName, state);
        }
    }
    
    /**
     * 检查是否为开启状态的熔断
     */
    public boolean isOpenState() {
        return "OPEN".equals(state);
    }
    
    /**
     * 检查是否为半开状态的熔断
     */
    public boolean isHalfOpenState() {
        return "HALF_OPEN".equals(state);
    }
}
