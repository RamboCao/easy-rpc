# 🎯 Easy RPC 具体异常类型使用指南

## 🚀 问题解决

### ⚠️ **之前的问题**
```java
// 😞 之前：所有异常都是 RuntimeException，无法区分具体错误类型
try {
    String result = userService.getUserById("123");
} catch (RuntimeException e) {
    // 😟 无法知道是限流、熔断还是重试失败
    log.error("RPC call failed: {}", e.getMessage());
    return "Service unavailable";
}
```

### ✅ **现在的解决方案**
```java
// 😊 现在：具体的异常类型，包含丰富的上下文信息
try {
    String result = userService.getUserById("123");
} catch (RateLimitException e) {
    // 🎯 明确知道是限流问题
    log.warn("Rate limit exceeded for {}: {}", e.getServiceName(), e.getFriendlyMessage());
    return getCachedData(userId); // 返回缓存数据
    
} catch (CircuitBreakerException e) {
    // 🎯 明确知道是熔断问题
    log.warn("Circuit breaker {} for {}: failure rate {:.1f}%", 
            e.getState(), e.getServiceName(), e.getFailureRate() * 100);
    return getFallbackData(userId); // 返回降级数据
    
} catch (RetryExhaustedException e) {
    // 🎯 明确知道是重试耗尽问题
    log.error("Retry exhausted for {}: {} attempts over {}ms, root cause: {}", 
            e.getServiceName(), e.getActualAttempts(), e.getTotalDuration(), e.getRootCauseType());
    return getErrorPage("服务暂时不可用"); // 返回错误页面
}
```

## 📊 异常信息对比

### 1. **限流异常**

#### 之前 ❌
```java
RuntimeException: RPC call failed: Request not permitted for rate limiter
```

#### 现在 ✅
```java
RateLimitException {
    serviceName: "HelloService",
    limitType: "rate_limit",
    limitValue: 100,
    friendlyMessage: "服务 [HelloService] 请求过于频繁，限制为每秒 100 次请求"
}
```

### 2. **熔断异常**

#### 之前 ❌
```java
RuntimeException: RPC call failed: Circuit breaker is OPEN
```

#### 现在 ✅
```java
CircuitBreakerException {
    serviceName: "HelloService",
    state: "OPEN",
    failureRate: 0.65,
    slowCallRate: 0.23,
    friendlyMessage: "服务 [HelloService] 熔断器已开启，暂时拒绝所有请求。失败率: 65.0%"
}
```

### 3. **重试耗尽异常**

#### 之前 ❌
```java
RuntimeException: RPC call failed: [原始异常信息不清楚]
```

#### 现在 ✅
```java
RetryExhaustedException {
    serviceName: "HelloService",
    maxAttempts: 3,
    actualAttempts: 3,
    totalDuration: 1500,
    rootCauseType: "ConnectException",
    friendlyMessage: "服务 [HelloService] 重试失败，已尝试 3 次，总耗时 1500ms，最后错误: Connection refused"
}
```

## 🧪 测试新功能

### 启动服务

1. **启动服务端**：
```bash
cd easy-rpc-example/easy-rpc-example-provider
mvn spring-boot:run
```

2. **启动客户端**：
```bash
cd easy-rpc-example/easy-rpc-example-consumer  
mvn spring-boot:run
```

### 测试接口

#### 1. **测试具体异常类型**
```bash
# 正常调用
curl http://localhost:9003/rpc-exception-demo/test-specific-exceptions/user123

# 触发限流（快速多次调用）
for i in {1..50}; do
  curl http://localhost:9003/rpc-exception-demo/test-specific-exceptions/user$i &
done
```

#### 2. **查看详细异常信息**
```bash
# 普通调用（可能触发各种异常）
curl http://localhost:9003/rpc-exception-demo/normal-call/user123

# 批量触发限流
curl "http://localhost:9003/rpc-exception-demo/trigger-rate-limit?count=100"

# 触发熔断（持续失败请求）
curl "http://localhost:9003/rpc-exception-demo/trigger-circuit-breaker?duration=30000"
```

### 响应示例

#### 限流异常响应
```json
{
  "success": false,
  "exceptionType": "RateLimitException",
  "specificInfo": {
    "serviceName": "HelloService",
    "limitType": "rate_limit", 
    "limitValue": 100,
    "friendlyMessage": "服务 [HelloService] 请求过于频繁，限制为每秒 100 次请求",
    "originalMessage": "Rate limit exceeded for service: HelloService"
  },
  "duration": "5ms",
  "requestId": 42,
  "timestamp": 1704067200000
}
```

#### 熔断异常响应
```json
{
  "success": false,
  "exceptionType": "CircuitBreakerException", 
  "specificInfo": {
    "serviceName": "HelloService",
    "state": "OPEN",
    "failureRate": 0.65,
    "slowCallRate": 0.23,
    "isOpenState": true,
    "isHalfOpenState": false,
    "friendlyMessage": "服务 [HelloService] 熔断器已开启，暂时拒绝所有请求。失败率: 65.0%",
    "originalMessage": "Circuit breaker is OPEN for service: HelloService"
  },
  "duration": "2ms",
  "requestId": 43,
  "timestamp": 1704067205000
}
```

## 💡 最佳实践

### 1. **异常处理策略**
```java
@ServiceReference
private UserService userService;

public UserInfo getUserInfo(String userId) {
    try {
        return userService.getUserInfo(userId);
        
    } catch (RateLimitException e) {
        // 限流：返回缓存数据
        log.warn("Rate limited, using cache: {}", e.getFriendlyMessage());
        return userCacheService.getCachedUser(userId);
        
    } catch (CircuitBreakerException e) {
        // 熔断：返回降级数据
        log.warn("Circuit breaker open, using fallback: {}", e.getFriendlyMessage());
        return UserInfo.builder()
                .id(userId)
                .name("Guest User")
                .status("degraded")
                .build();
                
    } catch (RetryExhaustedException e) {
        // 重试耗尽：记录详细信息并返回错误
        log.error("Service unavailable after retries: service={}, attempts={}/{}, duration={}ms, cause={}", 
                e.getServiceName(), e.getActualAttempts(), e.getMaxAttempts(), 
                e.getTotalDuration(), e.getRootCauseType());
        throw new ServiceUnavailableException("用户服务暂时不可用，请稍后重试");
    }
}
```

### 2. **监控和告警**
```java
@Component
public class RpcExceptionMonitor {
    
    private final MeterRegistry meterRegistry;
    
    @EventListener
    public void handleRateLimitException(RateLimitException e) {
        // 记录限流指标
        meterRegistry.counter("rpc.rate_limit", 
                "service", e.getServiceName(),
                "limit_type", e.getLimitType()).increment();
    }
    
    @EventListener  
    public void handleCircuitBreakerException(CircuitBreakerException e) {
        // 记录熔断指标
        meterRegistry.counter("rpc.circuit_breaker",
                "service", e.getServiceName(),
                "state", e.getState()).increment();
                
        // 发送告警
        if (e.isOpenState()) {
            alertService.sendAlert("熔断器开启", e.getFriendlyMessage());
        }
    }
    
    @EventListener
    public void handleRetryExhaustedException(RetryExhaustedException e) {
        // 记录重试指标
        meterRegistry.counter("rpc.retry_exhausted",
                "service", e.getServiceName(),
                "root_cause", e.getRootCauseType()).increment();
                
        meterRegistry.timer("rpc.retry_duration",
                "service", e.getServiceName())
                .record(e.getTotalDuration(), TimeUnit.MILLISECONDS);
    }
}
```

## 🎉 总结

现在你可以：

✅ **区分具体的异常类型**：限流、熔断、重试耗尽  
✅ **获取丰富的上下文信息**：服务名、状态、指标、耗时等  
✅ **实现精准的降级策略**：根据不同异常类型采取不同的处理方式  
✅ **便于监控和告警**：基于具体异常类型进行指标统计和告警  
✅ **提升调试效率**：清晰的异常信息帮助快速定位问题  

不再需要猜测 `RuntimeException` 背后的具体原因了！🎊
