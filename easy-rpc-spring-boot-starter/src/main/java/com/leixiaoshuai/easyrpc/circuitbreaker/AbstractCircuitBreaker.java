package com.leixiaoshuai.easyrpc.circuitbreaker;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * 熔断器抽象基类
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
public abstract class AbstractCircuitBreaker implements CircuitBreaker {
    
    protected final String name;
    protected final CircuitBreakerConfig config;
    protected final AtomicReference<CircuitBreakerState> state;
    protected final AtomicLong lastStateTransitionTime;
    
    // 统计指标
    protected final AtomicLong totalCalls = new AtomicLong(0);
    protected final AtomicLong successfulCalls = new AtomicLong(0);
    protected final AtomicLong failedCalls = new AtomicLong(0);
    protected final AtomicLong slowCalls = new AtomicLong(0);
    protected final AtomicLong notPermittedCalls = new AtomicLong(0);
    protected final AtomicLong totalResponseTime = new AtomicLong(0);
    
    public AbstractCircuitBreaker(String name, CircuitBreakerConfig config) {
        this.name = name;
        this.config = config;
        this.state = new AtomicReference<>(CircuitBreakerState.CLOSED);
        this.lastStateTransitionTime = new AtomicLong(Instant.now().toEpochMilli());
    }
    
    @Override
    public <T> T execute(Supplier<T> supplier) throws Exception {
        return executeCallable(supplier::get);
    }
    
    @Override
    public <T> T executeCallable(Callable<T> callable) throws Exception {
        if (!config.isEnabled()) {
            return callable.call();
        }
        
        // 检查是否允许执行
        if (!isCallPermitted()) {
            notPermittedCalls.incrementAndGet();
            throw new CircuitBreakerException(name, getState(), 
                "Circuit breaker is " + getState() + " and does not permit further calls");
        }
        
        long startTime = System.currentTimeMillis();
        try {
            T result = callable.call();
            long duration = System.currentTimeMillis() - startTime;
            onSuccess(duration);
            return result;
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            onError(duration, e);
            throw e;
        }
    }
    
    @Override
    public CircuitBreakerState getState() {
        return state.get();
    }
    
    @Override
    public String getName() {
        return name;
    }
    
    @Override
    public CircuitBreakerConfig getConfig() {
        return config;
    }
    
    @Override
    public CircuitBreakerMetrics getMetrics() {
        return new CircuitBreakerMetricsImpl();
    }
    
    @Override
    public void transitionToState(CircuitBreakerState newState) {
        CircuitBreakerState currentState = state.get();
        if (currentState != newState) {
            state.set(newState);
            lastStateTransitionTime.set(Instant.now().toEpochMilli());
            log.info("Circuit breaker [{}] state changed ({})",
                    name,
                    String.format("from: %s to: %s, timestamp: %d, totalCalls: %d",
                            currentState, newState,
                            lastStateTransitionTime.get(),
                            totalCalls.get()));
        }
    }
    
    @Override
    public void reset() {
        transitionToState(CircuitBreakerState.CLOSED);
        totalCalls.set(0);
        successfulCalls.set(0);
        failedCalls.set(0);
        slowCalls.set(0);
        notPermittedCalls.set(0);
        totalResponseTime.set(0);
        log.info("Circuit breaker [{}] has been reset ({})",
                name,
                String.format("state: %s, metrics: cleared", "CLOSED"));
    }
    
    /**
     * 检查是否允许调用
     * 
     * @return true 如果允许调用
     */
    protected abstract boolean isCallPermitted();
    
    /**
     * 处理成功调用
     * 
     * @param duration 调用耗时
     */
    protected void onSuccess(long duration) {
        totalCalls.incrementAndGet();
        successfulCalls.incrementAndGet();
        totalResponseTime.addAndGet(duration);
        
        if (duration > config.getSlowCallDurationThreshold()) {
            slowCalls.incrementAndGet();
        }
        
        onCallResult(true, duration);
    }
    
    /**
     * 处理失败调用
     * 
     * @param duration 调用耗时
     * @param exception 异常
     */
    protected void onError(long duration, Exception exception) {
        totalCalls.incrementAndGet();
        failedCalls.incrementAndGet();
        totalResponseTime.addAndGet(duration);
        
        if (duration > config.getSlowCallDurationThreshold()) {
            slowCalls.incrementAndGet();
        }
        
        onCallResult(false, duration);
    }
    
    /**
     * 处理调用结果，子类可以重写此方法实现具体的熔断逻辑
     * 
     * @param success 是否成功
     * @param duration 调用耗时
     */
    protected abstract void onCallResult(boolean success, long duration);
    
    /**
     * 内部指标实现类
     */
    private class CircuitBreakerMetricsImpl implements CircuitBreakerMetrics {
        
        @Override
        public long getNumberOfCalls() {
            return totalCalls.get();
        }
        
        @Override
        public long getNumberOfSuccessfulCalls() {
            return successfulCalls.get();
        }
        
        @Override
        public long getNumberOfFailedCalls() {
            return failedCalls.get();
        }
        
        @Override
        public long getNumberOfSlowCalls() {
            return slowCalls.get();
        }
        
        @Override
        public float getFailureRate() {
            long total = totalCalls.get();
            if (total == 0) {
                return 0.0f;
            }
            return (failedCalls.get() * 100.0f) / total;
        }
        
        @Override
        public float getSlowCallRate() {
            long total = totalCalls.get();
            if (total == 0) {
                return 0.0f;
            }
            return (slowCalls.get() * 100.0f) / total;
        }
        
        @Override
        public long getAverageResponseTime() {
            long total = totalCalls.get();
            if (total == 0) {
                return 0L;
            }
            return totalResponseTime.get() / total;
        }
        
        @Override
        public long getNumberOfNotPermittedCalls() {
            return notPermittedCalls.get();
        }
    }
}
