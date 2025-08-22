package com.leixiaoshuai.easyrpc.circuitbreaker;

/**
 * 熔断器指标
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public interface CircuitBreakerMetrics {
    
    /**
     * 获取总调用次数
     * 
     * @return 总调用次数
     */
    long getNumberOfCalls();
    
    /**
     * 获取成功调用次数
     * 
     * @return 成功调用次数
     */
    long getNumberOfSuccessfulCalls();
    
    /**
     * 获取失败调用次数
     * 
     * @return 失败调用次数
     */
    long getNumberOfFailedCalls();
    
    /**
     * 获取慢调用次数
     * 
     * @return 慢调用次数
     */
    long getNumberOfSlowCalls();
    
    /**
     * 获取失败率（百分比）
     * 
     * @return 失败率
     */
    float getFailureRate();
    
    /**
     * 获取慢调用率（百分比）
     * 
     * @return 慢调用率
     */
    float getSlowCallRate();
    
    /**
     * 获取平均响应时间（毫秒）
     * 
     * @return 平均响应时间
     */
    long getAverageResponseTime();
    
    /**
     * 获取被拒绝的调用次数
     * 
     * @return 被拒绝的调用次数
     */
    long getNumberOfNotPermittedCalls();
}

