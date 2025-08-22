package com.leixiaoshuai.easyrpc.circuitbreaker;

/**
 * 熔断器状态枚举
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public enum CircuitBreakerState {
    
    /**
     * 关闭状态：正常处理请求
     */
    CLOSED,
    
    /**
     * 开启状态：拒绝请求，直接返回失败
     */
    OPEN,
    
    /**
     * 半开状态：允许少量请求通过以测试服务是否恢复
     */
    HALF_OPEN
}

