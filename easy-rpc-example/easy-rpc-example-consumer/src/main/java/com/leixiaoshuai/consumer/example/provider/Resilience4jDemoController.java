//package com.leixiaoshuai.consumer.example.provider;
//
//import com.leixiaoshuai.consumer.service.UserServiceWithResilience4j;
//import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
//import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.HashMap;
//import java.util.Map;
//
///**
// * Resilience4j 演示控制器
// * 展示如何使用现成的限流和熔断器功能
// *
// * @author 雷小帅（公众号：爱笑的架构师）
// * @since 2024/01/01
// */
//@Slf4j
//@RestController
//@RequestMapping("/resilience4j")
//@RequiredArgsConstructor
//public class Resilience4jDemoController {
//
//    private final UserServiceWithResilience4j userService;
//    private final CircuitBreakerRegistry circuitBreakerRegistry;
//    private final RateLimiterRegistry rateLimiterRegistry;
//
//    /**
//     * 测试限流功能
//     * 访问：GET /resilience4j/rate-limit/test?userId=123
//     */
//    @GetMapping("/rate-limit/{userId}")
//    public String testRateLimit(@PathVariable String userId) {
//        return userService.getUserWithRateLimit(userId);
//    }
//
//    /**
//     * 测试熔断器功能
//     * 访问：GET /resilience4j/circuit-breaker/test?userId=123
//     */
//    @GetMapping("/circuit-breaker/{userId}")
//    public String testCircuitBreaker(@PathVariable String userId) {
//        return userService.getUserWithCircuitBreaker(userId);
//    }
//
//    /**
//     * 测试重试功能
//     * 访问：GET /resilience4j/retry/test?userId=123
//     */
//    @GetMapping("/retry/{userId}")
//    public String testRetry(@PathVariable String userId) {
//        return userService.getUserWithRetry(userId);
//    }
//
//    /**
//     * 测试组合保护功能
//     * 访问：GET /resilience4j/all-protections/test?userId=123
//     */
//    @GetMapping("/all-protections/{userId}")
//    public String testAllProtections(@PathVariable String userId) {
//        return userService.getUserWithAllProtections(userId);
//    }
//
//    /**
//     * 获取熔断器状态
//     * 访问：GET /resilience4j/circuit-breaker/status
//     */
//    @GetMapping("/circuit-breaker/status")
//    public Map<String, Object> getCircuitBreakerStatus() {
//        Map<String, Object> status = new HashMap<>();
//
//        circuitBreakerRegistry.getAllCircuitBreakers().forEach(cb -> {
//            Map<String, Object> cbStatus = new HashMap<>();
//            cbStatus.put("state", cb.getState().toString());
//            cbStatus.put("metrics", cb.getMetrics());
//            status.put(cb.getName(), cbStatus);
//        });
//
//        return status;
//    }
//
//    /**
//     * 获取限流器状态
//     * 访问：GET /resilience4j/rate-limiter/status
//     */
//    @GetMapping("/rate-limiter/status")
//    public Map<String, Object> getRateLimiterStatus() {
//        Map<String, Object> status = new HashMap<>();
//
//        rateLimiterRegistry.getAllRateLimiters().forEach(rl -> {
//            Map<String, Object> rlStatus = new HashMap<>();
//            rlStatus.put("availablePermissions", rl.getMetrics().getAvailablePermissions());
//            rlStatus.put("numberOfWaitingThreads", rl.getMetrics().getNumberOfWaitingThreads());
//            status.put(rl.getName(), rlStatus);
//        });
//
//        return status;
//    }
//
//    /**
//     * 重置熔断器状态
//     * 访问：POST /resilience4j/circuit-breaker/reset/{name}
//     */
//    @PostMapping("/circuit-breaker/reset/{name}")
//    public String resetCircuitBreaker(@PathVariable String name) {
//        circuitBreakerRegistry.circuitBreaker(name).reset();
//        return "Circuit breaker '" + name + "' has been reset";
//    }
//
//    /**
//     * 手动打开熔断器
//     * 访问：POST /resilience4j/circuit-breaker/force-open/{name}
//     */
//    @PostMapping("/circuit-breaker/force-open/{name}")
//    public String forceOpenCircuitBreaker(@PathVariable String name) {
//        circuitBreakerRegistry.circuitBreaker(name).transitionToForcedOpenState();
//        return "Circuit breaker '" + name + "' has been forced open";
//    }
//
//    /**
//     * 手动关闭熔断器
//     * 访问：POST /resilience4j/circuit-breaker/close/{name}
//     */
//    @PostMapping("/circuit-breaker/close/{name}")
//    public String closeCircuitBreaker(@PathVariable String name) {
//        circuitBreakerRegistry.circuitBreaker(name).transitionToClosedState();
//        return "Circuit breaker '" + name + "' has been closed";
//    }
//}
//
//
//
