package com.leixiaoshuai.easyrpc.circuitbreaker.impl;

import com.leixiaoshuai.easyrpc.circuitbreaker.AbstractCircuitBreaker;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerConfig;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerState;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Hystrix 风格的熔断器实现
 * 基于滑动窗口统计，使用失败率和慢调用率作为熔断条件
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
public class HystrixCircuitBreaker extends AbstractCircuitBreaker {
    
    // 滑动窗口相关
    private final SlidingWindow slidingWindow;
    
    // 半开状态下的调用计数器
    private final AtomicInteger halfOpenCallCount = new AtomicInteger(0);
    
    public HystrixCircuitBreaker(String name, CircuitBreakerConfig config) {
        super(name, config);
        this.slidingWindow = new SlidingWindow(config.getSlidingWindowSize());
    }
    
    @Override
    protected boolean isCallPermitted() {
        CircuitBreakerState currentState = getState();
        
        switch (currentState) {
            case CLOSED:
                return true;
            case OPEN:
                // 检查是否应该转换到半开状态
                if (shouldTransitionToHalfOpen()) {
                    transitionToState(CircuitBreakerState.HALF_OPEN);
                    halfOpenCallCount.set(0);
                    return true;
                }
                return false;
            case HALF_OPEN:
                // 半开状态下只允许有限数量的请求
                return halfOpenCallCount.get() < config.getPermittedNumberOfCallsInHalfOpenState();
            default:
                return false;
        }
    }
    
    @Override
    protected void onCallResult(boolean success, long duration) {
        CircuitBreakerState currentState = getState();
        
        // 记录调用结果到滑动窗口
        slidingWindow.recordCall(success, duration);
        
        if (currentState == CircuitBreakerState.HALF_OPEN) {
            handleHalfOpenState(success);
        } else if (currentState == CircuitBreakerState.CLOSED) {
            handleClosedState();
        }
    }
    
    /**
     * 处理关闭状态的逻辑
     */
    private void handleClosedState() {
        SlidingWindowMetrics metrics = slidingWindow.getMetrics();
        
        // 检查是否达到最小调用数量
        if (metrics.getTotalCalls() < config.getMinimumNumberOfCalls()) {
            return;
        }
        
        // 检查失败率是否超过阈值
        boolean failureRateExceeded = metrics.getFailureRate() >= config.getFailureRateThreshold();
        
        // 检查慢调用率是否超过阈值
        boolean slowCallRateExceeded = metrics.getSlowCallRate() >= config.getSlowCallRateThreshold();
        
        if (failureRateExceeded || slowCallRateExceeded) {
            log.warn("Circuit breaker [{}] opening ({})",
                    name,
                    String.format("failureRate: %.2f%%, slowCallRate: %.2f%%",
                            metrics.getFailureRate(), metrics.getSlowCallRate()));
            transitionToState(CircuitBreakerState.OPEN);
        }
    }
    
    /**
     * 处理半开状态的逻辑
     */
    private void handleHalfOpenState(boolean success) {
        int currentCount = halfOpenCallCount.incrementAndGet();
        
        if (!success) {
            // 半开状态下如果有失败，立即转为开启状态
            log.warn("Circuit breaker [{}] reopening ({})",
                    name,
                    String.format("reason: %s", "failure in half-open state"));
            transitionToState(CircuitBreakerState.OPEN);
            return;
        }
        
        // 如果半开状态下的所有调用都成功，转为关闭状态
        if (currentCount >= config.getPermittedNumberOfCallsInHalfOpenState()) {
            log.info("Circuit breaker [{}] closing after successful calls in half-open state ({})",
                    name,
                    String.format("successCalls: %d/%d", currentCount, config.getPermittedNumberOfCallsInHalfOpenState()));
            transitionToState(CircuitBreakerState.CLOSED);
            slidingWindow.reset(); // 重置统计窗口
        }
    }
    
    /**
     * 检查是否应该从开启状态转换到半开状态
     */
    private boolean shouldTransitionToHalfOpen() {
        long currentTime = Instant.now().toEpochMilli();
        long lastTransitionTime = lastStateTransitionTime.get();
        return (currentTime - lastTransitionTime) >= config.getWaitDurationInOpenState();
    }
    
    /**
     * 滑动窗口实现
     */
    private static class SlidingWindow {
        private final int windowSizeInSeconds;
        private final AtomicLong[] successCounts;
        private final AtomicLong[] totalCounts;
        private final AtomicLong[] slowCounts;
        private final AtomicLong currentSecond = new AtomicLong();
        
        public SlidingWindow(int windowSizeInSeconds) {
            this.windowSizeInSeconds = windowSizeInSeconds;
            this.successCounts = new AtomicLong[windowSizeInSeconds];
            this.totalCounts = new AtomicLong[windowSizeInSeconds];
            this.slowCounts = new AtomicLong[windowSizeInSeconds];
            
            for (int i = 0; i < windowSizeInSeconds; i++) {
                successCounts[i] = new AtomicLong(0);
                totalCounts[i] = new AtomicLong(0);
                slowCounts[i] = new AtomicLong(0);
            }
        }
        
        public void recordCall(boolean success, long duration) {
            long currentSecondValue = Instant.now().getEpochSecond();
            int index = (int) (currentSecondValue % windowSizeInSeconds);
            
            // 如果是新的秒，重置该位置的计数器
            if (currentSecond.get() != currentSecondValue) {
                currentSecond.set(currentSecondValue);
                successCounts[index].set(0);
                totalCounts[index].set(0);
                slowCounts[index].set(0);
            }
            
            totalCounts[index].incrementAndGet();
            if (success) {
                successCounts[index].incrementAndGet();
            }
        }
        
        public SlidingWindowMetrics getMetrics() {
            long totalCalls = 0;
            long successfulCalls = 0;
            long slowCalls = 0;
            
            for (int i = 0; i < windowSizeInSeconds; i++) {
                totalCalls += totalCounts[i].get();
                successfulCalls += successCounts[i].get();
                slowCalls += slowCounts[i].get();
            }
            
            return new SlidingWindowMetrics(totalCalls, successfulCalls, slowCalls);
        }
        
        public void reset() {
            for (int i = 0; i < windowSizeInSeconds; i++) {
                successCounts[i].set(0);
                totalCounts[i].set(0);
                slowCounts[i].set(0);
            }
        }
    }
    
    /**
     * 滑动窗口指标
     */
    private static class SlidingWindowMetrics {
        private final long totalCalls;
        private final long successfulCalls;
        private final long slowCalls;
        
        public SlidingWindowMetrics(long totalCalls, long successfulCalls, long slowCalls) {
            this.totalCalls = totalCalls;
            this.successfulCalls = successfulCalls;
            this.slowCalls = slowCalls;
        }
        
        public long getTotalCalls() {
            return totalCalls;
        }
        
        public float getFailureRate() {
            if (totalCalls == 0) {
                return 0.0f;
            }
            long failedCalls = totalCalls - successfulCalls;
            return (failedCalls * 100.0f) / totalCalls;
        }
        
        public float getSlowCallRate() {
            if (totalCalls == 0) {
                return 0.0f;
            }
            return (slowCalls * 100.0f) / totalCalls;
        }
    }
}
