package com.leixiaoshuai.easyrpc.circuitbreaker;

import java.util.concurrent.Callable;
import java.util.function.Supplier;

/**
 * 熔断器接口
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public interface CircuitBreaker {
    
    /**
     * 执行被熔断器保护的操作
     * 
     * @param supplier 需要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     * @throws CircuitBreakerException 当熔断器开启时抛出
     */
    <T> T execute(Supplier<T> supplier) throws Exception;
    
    /**
     * 执行被熔断器保护的操作（支持异常）
     * 
     * @param callable 需要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     * @throws Exception 操作执行过程中的异常
     * @throws CircuitBreakerException 当熔断器开启时抛出
     */
    <T> T executeCallable(Callable<T> callable) throws Exception;
    
    /**
     * 获取当前熔断器状态
     * 
     * @return 熔断器状态
     */
    CircuitBreakerState getState();
    
    /**
     * 获取熔断器名称
     * 
     * @return 熔断器名称
     */
    String getName();
    
    /**
     * 获取熔断器配置
     * 
     * @return 熔断器配置
     */
    CircuitBreakerConfig getConfig();
    
    /**
     * 获取熔断器指标
     * 
     * @return 熔断器指标
     */
    CircuitBreakerMetrics getMetrics();
    
    /**
     * 手动转换熔断器状态
     * 
     * @param state 目标状态
     */
    void transitionToState(CircuitBreakerState state);
    
    /**
     * 重置熔断器（清除统计数据并关闭熔断器）
     */
    void reset();
}



