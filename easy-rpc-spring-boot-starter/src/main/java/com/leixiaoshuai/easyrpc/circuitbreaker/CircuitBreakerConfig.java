package com.leixiaoshuai.easyrpc.circuitbreaker;

import lombok.Builder;
import lombok.Data;

/**
 * 熔断器配置
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Data
@Builder
public class CircuitBreakerConfig {
    
    /**
     * 失败率阈值（百分比，0-100）
     */
    @Builder.Default
    private int failureRateThreshold = 50;
    
    /**
     * 最小请求数量阈值，达到这个数量后才开始计算失败率
     */
    @Builder.Default
    private int minimumNumberOfCalls = 10;
    
    /**
     * 滑动窗口大小（秒）
     */
    @Builder.Default
    private int slidingWindowSize = 60;
    
    /**
     * 半开状态下允许的请求数量
     */
    @Builder.Default
    private int permittedNumberOfCallsInHalfOpenState = 3;
    
    /**
     * 熔断器开启后等待时间（毫秒），之后转为半开状态
     */
    @Builder.Default
    private long waitDurationInOpenState = 30000L;
    
    /**
     * 慢调用阈值（毫秒）
     */
    @Builder.Default
    private long slowCallDurationThreshold = 5000L;
    
    /**
     * 慢调用率阈值（百分比，0-100）
     */
    @Builder.Default
    private int slowCallRateThreshold = 50;
    
    /**
     * 是否启用熔断器
     */
    @Builder.Default
    private boolean enabled = true;
}

