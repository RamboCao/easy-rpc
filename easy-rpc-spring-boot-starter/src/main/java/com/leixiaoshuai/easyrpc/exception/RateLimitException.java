package com.leixiaoshuai.easyrpc.exception;

/**
 * 限流异常
 * 当请求被限流器拒绝时抛出
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public class RateLimitException extends RuntimeException {
    
    private final String serviceName;
    private final String limitType; // "rate_limit" or "concurrent_limit"
    private final long limitValue;
    
    public RateLimitException(String serviceName, String limitType, long limitValue) {
        super(String.format("Rate limit exceeded for service [%s]: %s limit is %d", 
                serviceName, limitType, limitValue));
        this.serviceName = serviceName;
        this.limitType = limitType;
        this.limitValue = limitValue;
    }
    
    public RateLimitException(String serviceName, String limitType, long limitValue, String message) {
        super(message);
        this.serviceName = serviceName;
        this.limitType = limitType;
        this.limitValue = limitValue;
    }
    
    public RateLimitException(String serviceName, String limitType, long limitValue, String message, Throwable cause) {
        super(message, cause);
        this.serviceName = serviceName;
        this.limitType = limitType;
        this.limitValue = limitValue;
    }
    
    public String getServiceName() {
        return serviceName;
    }
    
    public String getLimitType() {
        return limitType;
    }
    
    public long getLimitValue() {
        return limitValue;
    }
    
    /**
     * 获取人性化的错误描述
     */
    public String getFriendlyMessage() {
        switch (limitType) {
            case "rate_limit":
                return String.format("服务 [%s] 请求过于频繁，限制为每秒 %d 次请求", serviceName, limitValue);
            case "concurrent_limit":
                return String.format("服务 [%s] 并发请求过多，限制为 %d 个并发请求", serviceName, limitValue);
            default:
                return String.format("服务 [%s] 请求被限流", serviceName);
        }
    }
}
