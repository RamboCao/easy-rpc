package com.leixiaoshuai.consumer.example.provider;

import com.leixiaoshuai.easyrpc.annotation.ServiceReference;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerException;
import com.leixiaoshuai.easyrpc.example.provider.api.HelloService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 熔断器演示控制器
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@RestController
@RequestMapping("/demo/circuit-breaker")
public class CircuitBreakerDemoController {
    
    @ServiceReference
    private HelloService helloService;
    
    private final AtomicInteger callCounter = new AtomicInteger(0);
    
    /**
     * 正常调用示例
     */
    @GetMapping("/call")
    public ApiResponse<String> normalCall(@RequestParam(defaultValue = "World") String name) {
        int callNumber = callCounter.incrementAndGet();
        
        try {
            log.info("Making RPC call #{} to HelloService.sayHello({})", callNumber, name);
            String result = helloService.sayHello(name);
            log.info("RPC call #{} succeeded: {}", callNumber, result);
            
            return ApiResponse.success(result, "Call #" + callNumber + " succeeded");
        } catch (CircuitBreakerException e) {
            log.warn("RPC call #{} rejected by circuit breaker: {}", callNumber, e.getMessage());
            return ApiResponse.error("Circuit breaker is " + e.getState() + " - call rejected", 
                                   "Fallback response for call #" + callNumber);
        } catch (Exception e) {
            log.error("RPC call #{} failed: {}", callNumber, e.getMessage());
            return ApiResponse.error("RPC call failed: " + e.getMessage(), null);
        }
    }
    
    /**
     * 批量调用测试熔断器
     */
    @GetMapping("/batch-call")
    public ApiResponse<Map<String, Object>> batchCall(@RequestParam(defaultValue = "10") int count,
                                                     @RequestParam(defaultValue = "100") int intervalMs) {
        Map<String, Object> results = new HashMap<>();
        int successCount = 0;
        int failureCount = 0;
        int rejectedCount = 0;

        for (int i = 1; i <= count; i++) {
            try {
                helloService.sayHello("BatchTest-" + i);
                successCount++;
                log.info("Batch call {}/{} succeeded", i, count);

                // 等待间隔
                if (intervalMs > 0 && i < count) {
                    Thread.sleep(intervalMs);
                }
            } catch (CircuitBreakerException e) {
                rejectedCount++;
                log.warn("Batch call {}/{} rejected by circuit breaker", i, count);
                log.warn("Circuit breaker exception details", e);
            } catch (Exception e) {
                failureCount++;
                log.error("Batch call {}/{} failed", i, count);
                log.error("Exception: ", e);
            }
        }
        
        results.put("totalCalls", count);
        results.put("successCount", successCount);
        results.put("failureCount", failureCount);
        results.put("rejectedCount", rejectedCount);
        results.put("successRate", String.format("%.2f%%", (successCount * 100.0) / count));
        
        return ApiResponse.success(results, 
            String.format("Batch test completed: %d success, %d failed, %d rejected", 
                         successCount, failureCount, rejectedCount));
    }
    
    /**
     * 重置调用计数器
     */
    @GetMapping("/reset-counter")
    public ApiResponse<String> resetCounter() {
        int previousCount = callCounter.getAndSet(0);
        return ApiResponse.success("Counter reset from " + previousCount + " to 0", 
                                 "Call counter has been reset");
    }
    
    /**
     * 获取调用统计
     */
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCalls", callCounter.get());
        stats.put("timestamp", System.currentTimeMillis());
        
        return ApiResponse.success(stats, "Current call statistics");
    }
    
    /**
     * API 响应包装类
     */
    @Data
    public static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;
        private long timestamp;
        
        public ApiResponse() {
            this.timestamp = System.currentTimeMillis();
        }
        
        public static <T> ApiResponse<T> success(T data, String message) {
            ApiResponse<T> response = new ApiResponse<>();
            response.setSuccess(true);
            response.setMessage(message);
            response.setData(data);
            return response;
        }
        
        public static <T> ApiResponse<T> error(String message, T data) {
            ApiResponse<T> response = new ApiResponse<>();
            response.setSuccess(false);
            response.setMessage(message);
            response.setData(data);
            return response;
        }
    }
}



