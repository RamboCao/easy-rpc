package com.leixiaoshuai.easyrpc.property;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/28
 */

@ConfigurationProperties(prefix = "leixiaoshuai.easy.rpc")
@Data
public class RpcProperties {

    private Integer exposePort;

    private String register;

    private String registerAddress;

    private String protocol = "hessian";

    private String codec;

    private String compress = "gzip";
    
    private CircuitBreakerProperties circuitBreaker = new CircuitBreakerProperties();
    
    private Resilience4jProperties resilience4j = new Resilience4jProperties();
    

    
    /**
     * 熔断器配置属性
     */
    @Data
    public static class CircuitBreakerProperties {
        
        /**
         * 是否启用熔断器
         */
        private boolean enabled = false;
        
        /**
         * 熔断器类型：hystrix, resilience4j
         */
        private String type = "hystrix";
        
        /**
         * 失败率阈值（百分比，0-100）
         */
        private int failureRateThreshold = 50;
        
        /**
         * 最小请求数量阈值，达到这个数量后才开始计算失败率
         */
        private int minimumNumberOfCalls = 10;
        
        /**
         * 滑动窗口大小（秒）
         */
        private int slidingWindowSize = 60;
        
        /**
         * 半开状态下允许的请求数量
         */
        private int permittedNumberOfCallsInHalfOpenState = 3;
        
        /**
         * 熔断器开启后等待时间（毫秒），之后转为半开状态
         */
        private long waitDurationInOpenState = 30000L;
        
        /**
         * 慢调用阈值（毫秒）
         */
        private long slowCallDurationThreshold = 5000L;
        
        /**
         * 慢调用率阈值（百分比，0-100）
         */
        private int slowCallRateThreshold = 50;
        
        /**
         * 管理功能配置
         */
        private ManagementProperties management = new ManagementProperties();
        
        /**
         * 管理功能配置
         */
        @Data
        public static class ManagementProperties {
            /**
             * 是否启用管理功能（HTTP 端点）
             */
            private boolean enabled = false;
        }
    }
    
    /**
     * Resilience4j 配置属性
     */
    @Data
    public static class Resilience4jProperties {
        
        /**
         * 是否启用 Resilience4j
         */
        private boolean enabled = true;
        
        /**
         * 限流器配置
         */
        private RateLimiterProperties rateLimiter = new RateLimiterProperties();
        
        /**
         * 熔断器配置
         */
        private CircuitBreakerR4jProperties circuitBreaker = new CircuitBreakerR4jProperties();
        
        /**
         * 重试配置
         */
        private RetryProperties retry = new RetryProperties();
        
        /**
         * 限流器配置
         */
        @Data
        public static class RateLimiterProperties {
            /**
             * 是否启用限流器
             */
            private boolean enabled = true;
            
            /**
             * 每个周期允许的请求数
             */
            private int limitForPeriod = 100;
            
            /**
             * 周期时长（毫秒）
             */
            private long limitRefreshPeriod = 1000L;
            
            /**
             * 获取令牌的超时时间（毫秒）
             */
            private long timeoutDuration = 500L;
        }
        
        /**
         * 熔断器配置
         */
        @Data
        public static class CircuitBreakerR4jProperties {
            /**
             * 是否启用熔断器
             */
            private boolean enabled = true;
            
            /**
             * 失败率阈值（百分比）
             */
            private float failureRateThreshold = 50.0f;
            
            /**
             * 滑动窗口大小
             */
            private int slidingWindowSize = 20;
            
            /**
             * 最小调用次数
             */
            private int minimumNumberOfCalls = 10;
            
            /**
             * 半开状态下允许的调用次数
             */
            private int permittedNumberOfCallsInHalfOpenState = 3;
            
            /**
             * 开启状态的等待时间（毫秒）
             */
            private long waitDurationInOpenState = 10000L;
            
            /**
             * 慢调用时长阈值（毫秒）
             */
            private long slowCallDurationThreshold = 3000L;
            
            /**
             * 慢调用率阈值（百分比）
             */
            private float slowCallRateThreshold = 50.0f;
        }
        
        /**
         * 重试配置
         */
        @Data
        public static class RetryProperties {
            /**
             * 是否启用重试
             */
            private boolean enabled = true;
            
            /**
             * 最大重试次数
             */
            private int maxAttempts = 3;
            
            /**
             * 重试间隔（毫秒）
             */
            private long waitDuration = 500L;
        }
    }

}
