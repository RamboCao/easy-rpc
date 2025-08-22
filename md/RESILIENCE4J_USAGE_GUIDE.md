# Resilience4j 开箱即用限流熔断器使用指南

## 概述

Resilience4j 是一个专为 Java 8 和函数式编程设计的轻量级容错库，提供了**开箱即用**的限流、熔断、重试等功能，**无需自己写实现**。

## 优势

✅ **零代码实现** - 只需添加注解，无需写复杂的限流逻辑  
✅ **配置驱动** - 通过配置文件即可调整所有参数  
✅ **Spring Boot 集成** - 完美集成 Spring Boot 生态  
✅ **监控友好** - 自带指标收集和健康检查  
✅ **生产就绪** - 被众多大厂广泛使用  

## 快速开始

### 1. 添加依赖（已添加）

```xml
<!-- Resilience4j Spring Boot Starter -->
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-spring-boot2</artifactId>
    <version>1.7.1</version>
</dependency>
```

### 2. 配置文件

使用 `application-resilience4j.properties` 配置：

```properties
# 限流器配置 - 每秒最多10个请求
resilience4j.ratelimiter.instances.user-service.limit-for-period=10
resilience4j.ratelimiter.instances.user-service.limit-refresh-period=1s

# 熔断器配置 - 失败率50%时熔断
resilience4j.circuitbreaker.instances.user-service.failure-rate-threshold=50
resilience4j.circuitbreaker.instances.user-service.sliding-window-size=10
```

### 3. 使用注解（零代码实现）

```java
@Service
public class UserService {
    
    // 只需一个注解，自动限流
    @RateLimiter(name = "user-service", fallbackMethod = "fallback")
    public String getUser(String userId) {
        return "User: " + userId;
    }
    
    // 只需一个注解，自动熔断
    @CircuitBreaker(name = "user-service", fallbackMethod = "fallback")
    public String getUserProtected(String userId) {
        // 你的业务逻辑
        return callRemoteService(userId);
    }
    
    // 降级方法
    public String fallback(String userId, Exception ex) {
        return "服务暂不可用，请稍后重试";
    }
}
```

## 测试方法

### 1. 启动应用

```bash
# 使用 Resilience4j 配置启动
java -jar app.jar --spring.profiles.active=resilience4j
```

### 2. 测试限流

```bash
# 快速发送多个请求测试限流
for i in {1..20}; do
  curl "http://localhost:8080/resilience4j/rate-limit/user$i"
  echo
done
```

### 3. 测试熔断器

```bash
# 多次调用触发熔断
for i in {1..10}; do
  curl "http://localhost:8080/resilience4j/circuit-breaker/user$i"
  echo
done
```

### 4. 查看状态

```bash
# 查看熔断器状态
curl "http://localhost:8080/resilience4j/circuit-breaker/status"

# 查看限流器状态
curl "http://localhost:8080/resilience4j/rate-limiter/status"
```

## 配置参数说明

### 限流器参数

| 参数 | 说明 | 默认值 |
|------|------|--------|
| `limit-for-period` | 每个周期允许的请求数 | 50 |
| `limit-refresh-period` | 周期时长 | 500ns |
| `timeout-duration` | 等待令牌的超时时间 | 5s |

### 熔断器参数

| 参数 | 说明 | 默认值 |
|------|------|--------|
| `failure-rate-threshold` | 失败率阈值（%） | 50 |
| `sliding-window-size` | 滑动窗口大小 | 100 |
| `minimum-number-of-calls` | 最小调用数 | 100 |
| `wait-duration-in-open-state` | 熔断等待时间 | 60s |

### 重试参数

| 参数 | 说明 | 默认值 |
|------|------|--------|
| `max-attempts` | 最大重试次数 | 3 |
| `wait-duration` | 重试间隔 | 500ms |
| `enable-exponential-backoff` | 启用指数退避 | false |

## 监控和管理

### 1. 健康检查

访问：`http://localhost:8080/actuator/health`

```json
{
  "status": "UP",
  "components": {
    "circuitBreakers": {
      "status": "UP",
      "details": {
        "user-service": {
          "status": "UP",
          "details": {
            "state": "CLOSED",
            "failureRate": "0.0%"
          }
        }
      }
    }
  }
}
```

### 2. 指标收集

访问：`http://localhost:8080/actuator/metrics`

- `resilience4j.circuitbreaker.calls`
- `resilience4j.ratelimiter.available.permissions`
- `resilience4j.retry.calls`

### 3. 管理接口

```bash
# 重置熔断器
curl -X POST "http://localhost:8080/resilience4j/circuit-breaker/reset/user-service"

# 强制打开熔断器
curl -X POST "http://localhost:8080/resilience4j/circuit-breaker/force-open/user-service"
```

## 与其他方案对比

| 方案 | 复杂度 | 功能 | 维护成本 | 推荐度 |
|------|--------|------|----------|--------|
| **Resilience4j** | 低 | 丰富 | 低 | ⭐⭐⭐⭐⭐ |
| Guava RateLimiter | 中 | 限流 | 中 | ⭐⭐⭐ |
| Hystrix | 高 | 丰富 | 高（已停维） | ⭐⭐ |
| 自己实现 | 很高 | 定制 | 很高 | ⭐ |

## 最佳实践

### 1. 配置建议

```properties
# 生产环境推荐配置
resilience4j.ratelimiter.instances.default.limit-for-period=100
resilience4j.ratelimiter.instances.default.limit-refresh-period=1s
resilience4j.ratelimiter.instances.default.timeout-duration=0s

resilience4j.circuitbreaker.instances.default.failure-rate-threshold=50
resilience4j.circuitbreaker.instances.default.sliding-window-size=20
resilience4j.circuitbreaker.instances.default.minimum-number-of-calls=10
```

### 2. 降级策略

```java
// 返回缓存数据
public String fallback(String id, Exception ex) {
    return cacheService.get(id, "默认值");
}

// 返回简化数据
public UserInfo fallback(String id, Exception ex) {
    return UserInfo.builder().id(id).name("用户" + id).build();
}
```

### 3. 监控告警

```properties
# 启用监控
management.metrics.export.prometheus.enabled=true
management.endpoints.web.exposure.include=health,metrics,prometheus

# 配置告警阈值
resilience4j.circuitbreaker.instances.critical-service.failure-rate-threshold=30
```

## 总结

Resilience4j 提供了**完全开箱即用**的限流熔断解决方案：

1. **零代码** - 只需添加注解
2. **配置驱动** - 通过配置文件调整参数
3. **生产就绪** - 内置监控和管理功能
4. **维护简单** - 无需维护复杂的限流逻辑

相比自己实现限流逻辑，Resilience4j 可以节省大量开发和维护成本，是**强烈推荐**的方案。


