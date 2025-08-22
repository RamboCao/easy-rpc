package com.leixiaoshuai.easyrpc.circuitbreaker.monitoring;

/**
 * 熔断器事件监听器接口
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public interface CircuitBreakerEventListener {
    
    /**
     * 处理熔断器事件
     * 
     * @param event 熔断器事件
     */
    void onEvent(CircuitBreakerEvent event);
}

