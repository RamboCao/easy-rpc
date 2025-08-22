package com.leixiaoshuai.easyrpc.resilience4j;

import lombok.Builder;
import lombok.Data;

/**
 * RPC Resilience4j 配置类
 * 定义限流、熔断、重试等参数
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Data
@Builder
public class RpcResilience4jConfig {

    // ==================== 限流器配置 ====================
    
    /** 是否启用限流器 */
    @Builder.Default
    private boolean rateLimiterEnabled = true;
    
    /** 限流器：每个周期允许的请求数 */
    @Builder.Default
    private int rateLimiterLimitForPeriod = 1000;
    
    /** 限流器：周期时长（毫秒） */
    @Builder.Default
    private long rateLimiterLimitRefreshPeriod = 10000L;
    
    /** 限流器：获取令牌的超时时间（毫秒） */
    @Builder.Default
    private long rateLimiterTimeoutDuration = 500L;

    // ==================== 熔断器配置 ====================
    
    /** 是否启用熔断器 */
    @Builder.Default
    private boolean circuitBreakerEnabled = true;
    
    /** 熔断器：失败率阈值（百分比） */
    @Builder.Default
    private float circuitBreakerFailureRateThreshold = 50.0f;
    
    /** 熔断器：滑动窗口大小 */
    @Builder.Default
    private int circuitBreakerSlidingWindowSize = 20;
    
    /** 熔断器：最小调用次数 */
    @Builder.Default
    private int circuitBreakerMinimumNumberOfCalls = 10;
    
    /** 熔断器：半开状态下允许的调用次数 */
    @Builder.Default
    private int circuitBreakerPermittedNumberOfCallsInHalfOpenState = 3;
    
    /** 熔断器：开启状态的等待时间（毫秒） */
    @Builder.Default
    private long circuitBreakerWaitDurationInOpenState = 10000L;
    
    /** 熔断器：慢调用时长阈值（毫秒） */
    @Builder.Default
    private long circuitBreakerSlowCallDurationThreshold = 3000L;
    
    /** 熔断器：慢调用率阈值（百分比） */
    @Builder.Default
    private float circuitBreakerSlowCallRateThreshold = 50.0f;

    // ==================== 重试配置 ====================
    
    /** 是否启用重试 */
    @Builder.Default
    private boolean retryEnabled = true;
    
    /** 重试：最大重试次数 */
    @Builder.Default
    private int retryMaxAttempts = 3;
    
    /** 重试：重试间隔（毫秒） */
    @Builder.Default
    private long retryWaitDuration = 500L;

    // ==================== 服务级别配置 ====================
    
    /** 服务名称 */
    private String serviceName;
    
    /** 是否启用降级 */
    @Builder.Default
    private boolean fallbackEnabled = true;

    /**
     * 创建默认配置
     */
    public static RpcResilience4jConfig defaultConfig() {
        return RpcResilience4jConfig.builder().build();
    }

    /**
     * 创建宽松配置（适合内网高可用服务）
     */
    public static RpcResilience4jConfig lenientConfig() {
        return RpcResilience4jConfig.builder()
                .rateLimiterLimitForPeriod(500)  // 更高的限流
                .circuitBreakerFailureRateThreshold(70.0f)  // 更高的失败率才熔断
                .circuitBreakerMinimumNumberOfCalls(20)  // 更多调用才判断
                .retryMaxAttempts(2)  // 减少重试次数
                .build();
    }

    /**
     * 创建严格配置（适合外网不稳定服务）
     */
    public static RpcResilience4jConfig strictConfig() {
        return RpcResilience4jConfig.builder()
                .rateLimiterLimitForPeriod(50)  // 更严格的限流
                .circuitBreakerFailureRateThreshold(30.0f)  // 更低的失败率就熔断
                .circuitBreakerMinimumNumberOfCalls(5)  // 更少调用就判断
                .circuitBreakerWaitDurationInOpenState(30000L)  // 更长的熔断时间
                .retryMaxAttempts(5)  // 更多重试次数
                .build();
    }

    /**
     * 创建高性能配置（适合高频调用服务）
     */
    public static RpcResilience4jConfig highPerformanceConfig() {
        return RpcResilience4jConfig.builder()
                .rateLimiterLimitForPeriod(1000)  // 高限流
                .rateLimiterTimeoutDuration(100L)  // 快速超时
                .circuitBreakerSlowCallDurationThreshold(1000L)  // 更短的慢调用阈值
                .retryMaxAttempts(1)  // 减少重试避免级联
                .build();
    }

    /**
     * 根据服务类型创建配置
     */
    public static RpcResilience4jConfig forServiceType(String serviceType) {
        switch (serviceType.toLowerCase()) {
            case "critical":
                return strictConfig();
            case "internal":
                return lenientConfig();
            case "high-frequency":
                return highPerformanceConfig();
            default:
                return defaultConfig();
        }
    }
}



