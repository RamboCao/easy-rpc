package com.leixiaoshuai.easyrpc.circuitbreaker.impl;

import com.leixiaoshuai.easyrpc.circuitbreaker.AbstractCircuitBreaker;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerConfig;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerState;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Resilience4j 风格的熔断器实现
 * 使用计数窗口和时间窗口相结合的方式进行统计
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
public class Resilience4jCircuitBreaker extends AbstractCircuitBreaker {
    
    // 计数窗口
    private final CountBasedWindow countWindow;
    
    // 半开状态下的调用计数器和成功计数器
    private final AtomicInteger halfOpenCallCount = new AtomicInteger(0);
    private final AtomicInteger halfOpenSuccessCount = new AtomicInteger(0);
    
    public Resilience4jCircuitBreaker(String name, CircuitBreakerConfig config) {
        super(name, config);
        this.countWindow = new CountBasedWindow(config.getMinimumNumberOfCalls());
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
                    halfOpenSuccessCount.set(0);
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
        
        if (currentState == CircuitBreakerState.HALF_OPEN) {
            handleHalfOpenState(success, duration);
        } else if (currentState == CircuitBreakerState.CLOSED) {
            // 记录调用结果到计数窗口
            countWindow.recordCall(success, duration, config.getSlowCallDurationThreshold());
            handleClosedState();
        }
    }
    
    /**
     * 处理关闭状态的逻辑
     */
    @SuppressWarnings("all")
    private void handleClosedState() {
        CountWindowMetrics metrics = countWindow.getMetrics();
        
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
    private void handleHalfOpenState(boolean success, long duration) {
        int currentCount = halfOpenCallCount.incrementAndGet();
        
        if (success) {
            halfOpenSuccessCount.incrementAndGet();
        }
        
        // 如果达到了半开状态的最大允许调用数
        if (currentCount >= config.getPermittedNumberOfCallsInHalfOpenState()) {
            int successCount = halfOpenSuccessCount.get();
            float successRate = (successCount * 100.0f) / currentCount;
            
            // 根据成功率决定状态转换
            if (successRate >= (100 - config.getFailureRateThreshold())) {
                log.info("Circuit breaker [{}] closing after successful calls in half-open state ({})",
                        name,
                        String.format("successRate: %.2f%%, successCalls: %d/%d",
                                successRate, successCount, currentCount));
                transitionToState(CircuitBreakerState.CLOSED);
                countWindow.reset(); // 重置计数窗口
            } else {
                log.warn("Circuit breaker [{}] reopening ({})",
                        name,
                        String.format("reason: insufficient success rate, rate: %.2f%%", successRate));
                transitionToState(CircuitBreakerState.OPEN);
            }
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
     * 基于计数的滑动窗口实现
     */
    private static class CountBasedWindow {
        private final int windowSize;
        private final AtomicReference<CallRecord[]> window;
        private final AtomicInteger currentIndex = new AtomicInteger(0);
        private final AtomicInteger totalCalls = new AtomicInteger(0);
        
        public CountBasedWindow(int windowSize) {
            this.windowSize = windowSize;
            this.window = new AtomicReference<>(new CallRecord[windowSize]);
            
            // 初始化窗口
            CallRecord[] records = window.get();
            for (int i = 0; i < windowSize; i++) {
                records[i] = new CallRecord();
            }
        }
        
        public void recordCall(boolean success, long duration, long slowCallThreshold) {
            int index = currentIndex.getAndIncrement() % windowSize;
            CallRecord record = window.get()[index];
            
            record.success = success;
            record.duration = duration;
            record.slow = duration > slowCallThreshold;
            record.timestamp = Instant.now().toEpochMilli();
            
            totalCalls.incrementAndGet();
        }
        
        public CountWindowMetrics getMetrics() {
            CallRecord[] records = window.get();
            int actualSize = Math.min(totalCalls.get(), windowSize);
            
            if (actualSize == 0) {
                return new CountWindowMetrics(0, 0, 0);
            }
            
            int successCount = 0;
            int slowCount = 0;
            
            for (int i = 0; i < actualSize; i++) {
                CallRecord record = records[i];
                if (record.success) {
                    successCount++;
                }
                if (record.slow) {
                    slowCount++;
                }
            }
            
            return new CountWindowMetrics(actualSize, successCount, slowCount);
        }
        
        public void reset() {
            currentIndex.set(0);
            totalCalls.set(0);
            CallRecord[] records = window.get();
            for (int i = 0; i < windowSize; i++) {
                records[i] = new CallRecord();
            }
        }
    }
    
    /**
     * 调用记录
     */
    private static class CallRecord {
        volatile boolean success = false;
        volatile long duration = 0;
        volatile boolean slow = false;
        volatile long timestamp = 0;
    }
    
    /**
     * 计数窗口指标
     */
    private static class CountWindowMetrics {
        private final int totalCalls;
        private final int successfulCalls;
        private final int slowCalls;
        
        public CountWindowMetrics(int totalCalls, int successfulCalls, int slowCalls) {
            this.totalCalls = totalCalls;
            this.successfulCalls = successfulCalls;
            this.slowCalls = slowCalls;
        }
        
        public int getTotalCalls() {
            return totalCalls;
        }
        
        public float getFailureRate() {
            if (totalCalls == 0) {
                return 0.0f;
            }
            int failedCalls = totalCalls - successfulCalls;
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
