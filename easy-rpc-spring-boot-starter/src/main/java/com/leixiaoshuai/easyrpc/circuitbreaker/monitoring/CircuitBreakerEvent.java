package com.leixiaoshuai.easyrpc.circuitbreaker.monitoring;

import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerState;
import lombok.Data;

import java.time.Instant;

/**
 * 熔断器事件
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Data
public class CircuitBreakerEvent {
    
    /**
     * 事件类型
     */
    public enum EventType {
        STATE_TRANSITION,    // 状态转换
        CALL_SUCCESS,        // 调用成功
        CALL_FAILURE,        // 调用失败
        CALL_NOT_PERMITTED   // 调用被拒绝
    }
    
    private final String serviceName;
    private final EventType eventType;
    private final CircuitBreakerState fromState;
    private final CircuitBreakerState toState;
    private final long duration;
    private final String message;
    private final Instant timestamp;
    
    public CircuitBreakerEvent(String serviceName, EventType eventType, String message) {
        this(serviceName, eventType, null, null, 0L, message);
    }
    
    public CircuitBreakerEvent(String serviceName, EventType eventType, long duration, String message) {
        this(serviceName, eventType, null, null, duration, message);
    }
    
    public CircuitBreakerEvent(String serviceName, EventType eventType, 
                              CircuitBreakerState fromState, CircuitBreakerState toState, String message) {
        this(serviceName, eventType, fromState, toState, 0L, message);
    }
    
    public CircuitBreakerEvent(String serviceName, EventType eventType, 
                              CircuitBreakerState fromState, CircuitBreakerState toState, 
                              long duration, String message) {
        this.serviceName = serviceName;
        this.eventType = eventType;
        this.fromState = fromState;
        this.toState = toState;
        this.duration = duration;
        this.message = message;
        this.timestamp = Instant.now();
    }
}

