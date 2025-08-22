# Easy RPC + Resilience4j 异常处理指南

## 🎯 概述

当你的 RPC 调用失败时，系统会根据失败的原因和保护机制抛出不同类型的异常。理解这些异常类型有助于你更好地处理业务逻辑和错误恢复。

## 🚨 异常类型详解

### 1. **Easy RPC 自定义异常**

#### 🔴 **限流异常 (Rate Limiting)**

```java
// Easy RPC 自定义限流异常
com.leixiaoshuai.easyrpc.exception.RateLimitException

// 触发条件
- 超过配置的每秒请求数限制
- 获取令牌超时

// 异常信息
- serviceName: 触发限流的服务名
- limitType: 限流类型 ("rate_limit" 或 "concurrent_limit")
- limitValue: 限流阈值
- friendlyMessage: 人性化错误描述
```

**示例场景：**
```java
@ServiceReference
private UserService userService;

public void businessMethod() {
    try {
        // 如果超过限流：每秒100个请求
        String user = userService.getUserById("123");
    } catch (RateLimitException e) {
        // 限流异常处理
        log.warn("Rate limit exceeded: {}", e.getFriendlyMessage());
        log.info("Service: {}, Limit Type: {}, Limit Value: {}", 
                e.getServiceName(), e.getLimitType(), e.getLimitValue());
        // 可以返回缓存数据或默认值
        return getCachedUser("123");
    }
}
```

#### 🔴 **熔断异常 (Circuit Breaking)**

```java
// Easy RPC 自定义熔断异常
com.leixiaoshuai.easyrpc.exception.CircuitBreakerException

// 触发条件
- 熔断器处于 OPEN 状态
- 失败率超过阈值（默认50%）
- 慢调用率超过阈值

// 异常信息
- serviceName: 触发熔断的服务名
- state: 熔断器状态 ("OPEN", "HALF_OPEN", "CLOSED")
- failureRate: 失败率
- slowCallRate: 慢调用率
- friendlyMessage: 人性化错误描述
```

**示例场景：**
```java
try {
    String user = userService.getUserById("123");
} catch (CircuitBreakerException e) {
    // 熔断异常处理
    log.warn("Circuit breaker is {}: {}", e.getState(), e.getFriendlyMessage());
    log.info("Service: {}, Failure Rate: {:.2f}%, Slow Call Rate: {:.2f}%", 
            e.getServiceName(), e.getFailureRate() * 100, e.getSlowCallRate() * 100);
    // 可以返回降级数据
    return "Service temporarily unavailable";
}
```

#### 🔴 **重试耗尽异常 (Retry Exhausted)**

```java
// Easy RPC 自定义重试异常
com.leixiaoshuai.easyrpc.exception.RetryExhaustedException

// 触发条件
- 重试次数达到上限（默认3次）
- 所有重试都失败

// 异常信息
- serviceName: 触发重试的服务名
- maxAttempts: 最大重试次数
- actualAttempts: 实际重试次数
- totalDuration: 总耗时（毫秒）
- lastException: 最后一次异常
- rootCauseType: 根本原因异常类型
- friendlyMessage: 人性化错误描述
```

**示例场景：**
```java
try {
    String user = userService.getUserById("123");
} catch (RetryExhaustedException e) {
    // 重试耗尽异常处理
    log.error("Service call failed after {} attempts: {}", 
            e.getActualAttempts(), e.getFriendlyMessage());
    log.info("Service: {}, Attempts: {}/{}, Duration: {}ms, Root Cause: {}", 
            e.getServiceName(), e.getActualAttempts(), e.getMaxAttempts(), 
            e.getTotalDuration(), e.getRootCauseType());
    // 可以返回缓存数据或错误页面
    return getErrorResponse("服务暂时不可用，请稍后重试");
}
```

### 2. **兼容性说明**

系统仍然支持原始的 Resilience4j 异常类型，以保证向后兼容：

```java
// 原始 Resilience4j 异常（仍然支持）
io.github.resilience4j.ratelimiter.RequestNotPermitted
io.github.resilience4j.circuitbreaker.CallNotPermittedException

// 建议使用新的自定义异常获得更丰富的信息
com.leixiaoshuai.easyrpc.exception.RateLimitException
com.leixiaoshuai.easyrpc.exception.CircuitBreakerException
com.leixiaoshuai.easyrpc.exception.RetryExhaustedException
```

### 3. **Easy RPC 框架异常**

#### 🔴 **RPC 异常 (RpcException)**

```java
// Easy RPC 框架异常
com.leixiaoshuai.easyrpc.exception.RpcException

// 触发条件
- 服务发现失败：找不到可用的服务提供者
- 服务注册失败
```

**示例场景：**
```java
try {
    String user = userService.getUserById("123");
} catch (RpcException e) {
    // RPC 框架异常
    log.error("RPC framework error: {}", e.getMessage());
    if (e.getMessage().contains("No rpc servers found")) {
        // 服务不可用，可以尝试其他服务或返回错误
        throw new ServiceUnavailableException("User service is down");
    }
}
```

#### 🔴 **网络通信异常**

```java
// 底层网络异常（包装在 RuntimeException 中）
java.lang.RuntimeException: RPC request failed for method: xxx

// 常见原因
- 网络连接超时
- 服务端不可达
- 序列化/反序列化失败
```

### 3. **业务异常**

#### 🔴 **服务端业务异常**

```java
// 服务端抛出的业务异常会直接传播到客户端
// 保持原有异常类型和消息
```

**示例：**
```java
// 服务端代码
@Service
public class UserServiceImpl implements UserService {
    public String getUserById(String id) {
        if (!isValidId(id)) {
            throw new IllegalArgumentException("Invalid user ID: " + id);
        }
        // ...
    }
}

// 客户端会收到相同的异常
try {
    String user = userService.getUserById("invalid-id");
} catch (IllegalArgumentException e) {
    // 直接收到服务端的业务异常
    log.warn("Invalid request: {}", e.getMessage());
}
```

## 🛡️ 异常处理策略

### 1. **分层异常处理**

```java
@Service
public class OrderService {
    
    @ServiceReference
    private UserService userService;
    
    @ServiceReference  
    private PaymentService paymentService;
    
    public Order createOrder(String userId, BigDecimal amount) {
        try {
            // 1. 获取用户信息
            User user = getUserWithFallback(userId);
            
            // 2. 处理支付
            Payment payment = processPaymentWithFallback(amount);
            
            return new Order(user, payment);
            
        } catch (Exception e) {
            log.error("Order creation failed", e);
            throw new OrderCreationException("Unable to create order", e);
        }
    }
    
    private User getUserWithFallback(String userId) {
        try {
            return userService.getUserById(userId);
        } catch (RequestNotPermitted e) {
            // 限流降级：返回基础用户信息
            log.warn("User service rate limited, using fallback");
            return getBasicUserInfo(userId);
        } catch (CallNotPermittedException e) {
            // 熔断降级：返回缓存用户
            log.warn("User service circuit breaker open, using cache");
            return getCachedUser(userId);
        } catch (RpcException e) {
            // 服务不可用：抛出业务异常
            throw new UserServiceUnavailableException("User service is down");
        }
    }
}
```

### 2. **全局异常处理**

```java
@ControllerAdvice
public class RpcExceptionHandler {
    
    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<String> handleRateLimit(RequestNotPermitted e) {
        log.warn("Rate limit exceeded: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .body("Service temporarily busy, please try again later");
    }
    
    @ExceptionHandler(CallNotPermittedException.class)
    public ResponseEntity<String> handleCircuitBreaker(CallNotPermittedException e) {
        log.warn("Circuit breaker open: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body("Service temporarily unavailable");
    }
    
    @ExceptionHandler(RpcException.class)
    public ResponseEntity<String> handleRpcException(RpcException e) {
        log.error("RPC error: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body("Internal service error");
    }
}
```

## 📊 异常监控和告警

### 1. **异常统计**

```java
@Component
public class RpcExceptionMonitor {
    
    private final MeterRegistry meterRegistry;
    private final Counter rateLimitCounter;
    private final Counter circuitBreakerCounter;
    private final Counter rpcErrorCounter;
    
    public RpcExceptionMonitor(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.rateLimitCounter = Counter.builder("rpc.rate.limit.exceeded")
            .description("RPC rate limit exceeded count")
            .register(meterRegistry);
        this.circuitBreakerCounter = Counter.builder("rpc.circuit.breaker.open")
            .description("RPC circuit breaker open count")
            .register(meterRegistry);
        this.rpcErrorCounter = Counter.builder("rpc.error.count")
            .description("RPC error count")
            .register(meterRegistry);
    }
    
    @EventListener
    public void handleRpcException(RpcExceptionEvent event) {
        Exception exception = event.getException();
        
        if (exception instanceof RequestNotPermitted) {
            rateLimitCounter.increment();
        } else if (exception instanceof CallNotPermittedException) {
            circuitBreakerCounter.increment();
        } else if (exception instanceof RpcException) {
            rpcErrorCounter.increment();
        }
    }
}
```

### 2. **健康检查**

```java
@Component
public class RpcHealthIndicator implements HealthIndicator {
    
    @Autowired
    private RpcResilience4jManager resilience4jManager;
    
    @Override
    public Health health() {
        try {
            // 检查关键服务的熔断器状态
            String userServiceStatus = resilience4jManager.getCircuitBreakerStatus("UserService");
            String paymentServiceStatus = resilience4jManager.getCircuitBreakerStatus("PaymentService");
            
            if ("OPEN".equals(userServiceStatus) || "OPEN".equals(paymentServiceStatus)) {
                return Health.down()
                    .withDetail("userService", userServiceStatus)
                    .withDetail("paymentService", paymentServiceStatus)
                    .build();
            }
            
            return Health.up()
                .withDetail("userService", userServiceStatus)
                .withDetail("paymentService", paymentServiceStatus)
                .build();
                
        } catch (Exception e) {
            return Health.down(e).build();
        }
    }
}
```

## 🔧 配置建议

### 1. **异常重试配置**

```properties
# 定义哪些异常需要重试
leixiaoshuai.easy.rpc.resilience4j.retry.retry-exceptions=java.lang.RuntimeException,java.lang.InterruptedException

# 定义哪些异常不重试  
leixiaoshuai.easy.rpc.resilience4j.retry.ignore-exceptions=java.lang.IllegalArgumentException,javax.validation.ValidationException
```

### 2. **熔断器异常配置**

```properties
# 记录哪些异常为失败
leixiaoshuai.easy.rpc.resilience4j.circuit-breaker.record-exceptions=java.lang.Exception

# 忽略哪些异常（不计入失败率）
leixiaoshuai.easy.rpc.resilience4j.circuit-breaker.ignore-exceptions=java.lang.IllegalArgumentException
```

## 🎯 最佳实践

### 1. **异常处理原则**

- **快速失败** - 不要在异常处理中进行耗时操作
- **优雅降级** - 提供备用方案，保证核心功能可用
- **监控告警** - 记录异常指标，及时发现问题
- **用户友好** - 向用户返回友好的错误信息

### 2. **降级策略**

```java
public class UserServiceFallback {
    
    // 限流降级：返回基础信息
    public User rateLimitFallback(String userId) {
        return User.builder()
            .id(userId)
            .name("Guest User")
            .build();
    }
    
    // 熔断降级：返回缓存数据
    public User circuitBreakerFallback(String userId) {
        return cacheManager.getUser(userId)
            .orElse(getDefaultUser());
    }
    
    // 服务不可用：返回错误信息
    public User serviceUnavailableFallback(String userId) {
        throw new ServiceTemporarilyUnavailableException(
            "User service is temporarily unavailable");
    }
}
```

## 📝 总结

### **异常类型汇总**

| 异常类型 | 触发原因 | 处理建议 |
|---------|----------|----------|
| `RequestNotPermitted` | 超过限流阈值 | 等待重试或降级处理 |
| `CallNotPermittedException` | 熔断器开启 | 使用缓存或降级数据 |
| `RpcException` | 服务发现失败 | 检查服务状态，考虑降级 |
| `RuntimeException` | 网络/序列化错误 | 重试或报告错误 |
| 业务异常 | 服务端业务逻辑 | 根据具体业务处理 |

### **关键要点**

✅ **所有异常都会被适当包装和传播**  
✅ **Resilience4j 异常提供了丰富的上下文信息**  
✅ **支持细粒度的异常处理和降级策略**  
✅ **集成 Spring Boot 的全局异常处理机制**  
✅ **提供监控和健康检查支持**  

通过合理的异常处理，你的系统将具备更强的容错能力和用户体验！


