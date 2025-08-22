package com.leixiaoshuai.easyrpc.circuitbreaker.monitoring;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * 默认熔断器事件监听器实现
 * 将事件记录到日志中
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@Component
@ConditionalOnMissingBean(CircuitBreakerEventListener.class)
public class DefaultCircuitBreakerEventListener implements CircuitBreakerEventListener {
    
    @Override
    public void onEvent(CircuitBreakerEvent event) {
        switch (event.getEventType()) {
            case STATE_TRANSITION:
                log.info("Circuit breaker [{}] state changed ({})",
                        event.getServiceName(),
                        String.format("from: %s to: %s, reason: %s",
                                event.getFromState(), event.getToState(), event.getMessage()));
                break;
            case CALL_SUCCESS:
                log.debug("Circuit breaker [{}] call succeeded ({})",
                        event.getServiceName(),
                        String.format("duration: %dms, message: %s",
                                event.getDuration(), event.getMessage()));
                break;
            case CALL_FAILURE:
                log.warn("Circuit breaker [{}] call failed ({})",
                        event.getServiceName(),
                        String.format("duration: %dms, reason: %s",
                                event.getDuration(), event.getMessage()));
                break;
            case CALL_NOT_PERMITTED:
                log.warn("Circuit breaker [{}] call not permitted ({})",
                        event.getServiceName(),
                        String.format("reason: %s", event.getMessage()));
                break;
            default:
                log.debug("Circuit breaker [{}] event received ({})",
                        event.getServiceName(),
                        String.format("type: %s, message: %s",
                                event.getEventType(), event.getMessage()));
        }
    }
}
