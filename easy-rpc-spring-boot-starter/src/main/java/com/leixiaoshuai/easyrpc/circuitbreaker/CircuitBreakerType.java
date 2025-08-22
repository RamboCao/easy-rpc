package com.leixiaoshuai.easyrpc.circuitbreaker;

/**
 * 熔断器类型枚举
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public enum CircuitBreakerType {
    
    /**
     * Hystrix 风格熔断器
     */
    HYSTRIX("hystrix"),
    
    /**
     * Resilience4j 风格熔断器
     */
    RESILIENCE4J("resilience4j");
    
    private final String name;
    
    CircuitBreakerType(String name) {
        this.name = name;
    }
    
    public String getName() {
        return name;
    }
    
    public static CircuitBreakerType fromName(String name) {
        for (CircuitBreakerType type : values()) {
            if (type.getName().equalsIgnoreCase(name)) {
                return type;
            }
        }
        return HYSTRIX; // 默认使用 Hystrix
    }
}

