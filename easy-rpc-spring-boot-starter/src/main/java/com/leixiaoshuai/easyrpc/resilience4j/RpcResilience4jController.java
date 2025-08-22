package com.leixiaoshuai.easyrpc.resilience4j;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * RPC Resilience4j 管理控制器
 * 提供监控和管理接口
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@RestController
@RequestMapping("/easy-rpc/resilience4j")
@RequiredArgsConstructor
@ConditionalOnClass(RestController.class)
@ConditionalOnProperty(prefix = "leixiaoshuai.easy.rpc.resilience4j", name = "management.enabled", havingValue = "true")
public class RpcResilience4jController {

    private final RpcResilience4jManager resilience4jManager;

    /**
     * 获取所有服务的状态概览
     * GET /easy-rpc/resilience4j/status
     */
    @GetMapping("/status")
    public Map<String, Object> getOverallStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("timestamp", System.currentTimeMillis());
        status.put("status", "UP");
        status.put("message", "RPC Resilience4j is running");
        return status;
    }

    /**
     * 获取指定服务的熔断器状态
     * GET /easy-rpc/resilience4j/circuit-breaker/{serviceName}/status
     */
    @GetMapping("/circuit-breaker/{serviceName}/status")
    public Map<String, Object> getCircuitBreakerStatus(@PathVariable String serviceName) {
        Map<String, Object> status = new HashMap<>();
        status.put("serviceName", serviceName);
        status.put("state", resilience4jManager.getCircuitBreakerStatus(serviceName));
        status.put("timestamp", System.currentTimeMillis());
        return status;
    }

    /**
     * 获取指定服务的限流器状态
     * GET /easy-rpc/resilience4j/rate-limiter/{serviceName}/status
     */
    @GetMapping("/rate-limiter/{serviceName}/status")
    public Map<String, Object> getRateLimiterStatus(@PathVariable String serviceName) {
        Map<String, Object> status = new HashMap<>();
        status.put("serviceName", serviceName);
        status.put("status", resilience4jManager.getRateLimiterStatus(serviceName));
        status.put("timestamp", System.currentTimeMillis());
        return status;
    }

    /**
     * 重置指定服务的熔断器
     * POST /easy-rpc/resilience4j/circuit-breaker/{serviceName}/reset
     */
    @PostMapping("/circuit-breaker/{serviceName}/reset")
    public Map<String, Object> resetCircuitBreaker(@PathVariable String serviceName) {
        resilience4jManager.resetCircuitBreaker(serviceName);
        
        Map<String, Object> result = new HashMap<>();
        result.put("serviceName", serviceName);
        result.put("action", "reset");
        result.put("message", "Circuit breaker reset successfully");
        result.put("timestamp", System.currentTimeMillis());
        
        log.info("Circuit breaker reset ({})",
                String.format("serviceName: %s", serviceName));
        return result;
    }

    /**
     * 清理所有缓存
     * POST /easy-rpc/resilience4j/cache/clear
     */
    @PostMapping("/cache/clear")
    public Map<String, Object> clearCache() {
        resilience4jManager.clearCache();
        
        Map<String, Object> result = new HashMap<>();
        result.put("action", "clearCache");
        result.put("message", "All caches cleared successfully");
        result.put("timestamp", System.currentTimeMillis());
        
        log.info("All RPC Resilience4j caches cleared ({})",
                String.format("timestamp: %d", System.currentTimeMillis()));
        return result;
    }

    /**
     * 获取配置信息
     * GET /easy-rpc/resilience4j/config
     */
    @GetMapping("/config")
    public Map<String, Object> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("defaultConfig", RpcResilience4jConfig.defaultConfig());
        config.put("lenientConfig", RpcResilience4jConfig.lenientConfig());
        config.put("strictConfig", RpcResilience4jConfig.strictConfig());
        config.put("highPerformanceConfig", RpcResilience4jConfig.highPerformanceConfig());
        return config;
    }

    /**
     * 健康检查
     * GET /easy-rpc/resilience4j/health
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("component", "easy-rpc-resilience4j");
        health.put("timestamp", System.currentTimeMillis());
        
        Map<String, Object> details = new HashMap<>();
        details.put("manager", "RpcResilience4jManager");
        details.put("features", new String[]{"rate-limiting", "circuit-breaking", "retry"});
        health.put("details", details);
        
        return health;
    }
}

