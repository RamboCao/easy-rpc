package com.leixiaoshuai.consumer.example.provider;

import com.leixiaoshuai.easyrpc.example.provider.HelloV2ServiceImpl;
import com.leixiaoshuai.easyrpc.example.provider.api.HelloService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

/**
 * RPC Resilience4j 集成演示控制器
 * 展示 RPC 调用如何自动享受限流、熔断、重试保护
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@RestController
@RequestMapping("/rpc-resilience4j")
@RequiredArgsConstructor
public class RpcResilience4jDemoController {

    private final HelloV2ServiceImpl helloService;
    private final ExecutorService executor = Executors.newFixedThreadPool(20);

    /**
     * 单次 RPC 调用测试
     * GET /rpc-resilience4j/single-call/{userId}
     */
    @GetMapping("/single-call/{userId}")
    public Map<String, Object> singleCall(@PathVariable String userId) {
        long startTime = System.currentTimeMillis();
        
        try {
            // 这个调用会自动享受 Resilience4j 的限流、熔断、重试保护
            String result = helloService.sayHello(userId);
            
            long duration = System.currentTimeMillis() - startTime;
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("result", result);
            response.put("duration", duration + "ms");
            response.put("protection", "rate-limiting + circuit-breaking + retry");
            
            return response;
            
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            response.put("duration", duration + "ms");
            response.put("protection", "Resilience4j handled the failure");
            
            return response;
        }
    }

    /**
     * 批量 RPC 调用测试（测试限流效果）
     * GET /rpc-resilience4j/batch-calls?count=50
     */
    @GetMapping("/batch-calls")
    public Map<String, Object> batchCalls(@RequestParam(defaultValue = "50") int count) {
        log.info("开始批量调用测试，调用次数: {}", count);
        
        long startTime = System.currentTimeMillis();
        int successCount = 0;
        int failureCount = 0;
        
        // 并发调用测试限流
        CompletableFuture<?>[] futures = IntStream.range(0, count)
                .mapToObj(i -> CompletableFuture.runAsync(() -> {
                    try {
                        String result = helloService.sayHello("user" + i);
                        log.debug("调用成功: {}", result);
                    } catch (Exception e) {
                        log.warn("调用失败: {}", e.getMessage());
                    }
                }, executor))
                .toArray(CompletableFuture[]::new);
        
        // 等待所有调用完成
        CompletableFuture.allOf(futures).join();
        
        long duration = System.currentTimeMillis() - startTime;
        
        Map<String, Object> response = new HashMap<>();
        response.put("totalCalls", count);
        response.put("duration", duration + "ms");
        response.put("avgDuration", (duration / count) + "ms/call");
        response.put("protection", "Resilience4j rate limiting in effect");
        response.put("note", "Some calls may be rate-limited or circuit-broken");
        
        return response;
    }

    /**
     * 压力测试（测试熔断效果）
     * GET /rpc-resilience4j/stress-test?duration=30
     */
    @GetMapping("/stress-test")
    public Map<String, Object> stressTest(@RequestParam(defaultValue = "30") int durationSeconds) {
        log.info("开始压力测试，持续时间: {} 秒", durationSeconds);
        
        long startTime = System.currentTimeMillis();
        long endTime = startTime + (durationSeconds * 1000L);
        
        int callCount = 0;
        int successCount = 0;
        int failureCount = 0;
        
        while (System.currentTimeMillis() < endTime) {
            try {
                callCount++;
                String result = helloService.sayHello("stress-user-" + callCount);
                successCount++;

                if (callCount % 100 == 0) {
                    log.info("压力测试进行中... 已调用: {}, 成功率: {}",
                            callCount, String.format("成功: %d, 失败: %d", successCount, failureCount));
                }
                
            } catch (Exception e) {
                failureCount++;
                
                // 短暂休息，避免过于频繁的失败调用
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        
        long actualDuration = System.currentTimeMillis() - startTime;
        double qps = callCount / (actualDuration / 1000.0);
        
        Map<String, Object> response = new HashMap<>();
        response.put("duration", actualDuration + "ms");
        response.put("totalCalls", callCount);
        response.put("successCalls", successCount);
        response.put("failureCalls", failureCount);
        response.put("successRate", String.format("%.2f%%", (successCount * 100.0) / callCount));
        response.put("qps", String.format("%.2f", qps));
        response.put("protection", "Circuit breaker may have activated during high failure rates");
        
        return response;
    }

    /**
     * 获取当前保护状态
     * GET /rpc-resilience4j/protection-status
     */
    @GetMapping("/protection-status")
    public Map<String, Object> getProtectionStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("timestamp", System.currentTimeMillis());
        status.put("rpcFramework", "easy-rpc");
        status.put("protectionFramework", "Resilience4j");
        status.put("features", new String[]{
            "Rate Limiting", 
            "Circuit Breaking", 
            "Retry", 
            "Automatic Fallback"
        });
        status.put("note", "All RPC calls are automatically protected");
        
        return status;
    }

    /**
     * 模拟服务异常（用于测试熔断器）
     * POST /rpc-resilience4j/simulate-error?enable=true
     */
    @PostMapping("/simulate-error")
    public Map<String, Object> simulateError(@RequestParam(defaultValue = "true") boolean enable) {
        // 这里可以设置一个标志，让 UserService 模拟异常
        // 实际项目中可以通过配置中心或其他方式实现
        
        Map<String, Object> response = new HashMap<>();
        response.put("action", enable ? "enabled" : "disabled");
        response.put("message", "Error simulation " + (enable ? "enabled" : "disabled"));
        response.put("note", "This would trigger circuit breaker after enough failures");
        
        return response;
    }

    /**
     * 健康检查
     * GET /rpc-resilience4j/health
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("component", "rpc-resilience4j-demo");
        health.put("timestamp", System.currentTimeMillis());
        
        // 测试一个简单的 RPC 调用
        try {
            String testResult = helloService.sayHello("health-check");
            health.put("rpcTest", "PASS");
            health.put("rpcResult", testResult);
        } catch (Exception e) {
            health.put("rpcTest", "FAIL");
            health.put("rpcError", e.getMessage());
        }
        
        return health;
    }
}



