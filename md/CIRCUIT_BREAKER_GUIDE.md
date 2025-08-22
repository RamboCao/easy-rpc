# Easy RPC 熔断机制使用指南

## 概述

Easy RPC 框架集成了强大的熔断机制，支持 Hystrix 和 Resilience4j 两种风格的熔断器实现，可以有效防止服务雪崩，提高系统的稳定性和可用性。

## 核心特性

### 1. 多种熔断器实现
- **Hystrix 风格**：基于滑动时间窗口的统计方式
- **Resilience4j 风格**：基于计数窗口的统计方式

### 2. 三种状态管理
- **CLOSED（关闭）**：正常处理请求
- **OPEN（开启）**：拒绝请求，直接返回失败
- **HALF_OPEN（半开）**：允许少量请求通过以测试服务是否恢复

### 3. 灵活的配置方式
- 支持全局配置和服务级别配置
- 可配置失败率阈值、慢调用阈值等多种参数
- 支持运行时动态管理

### 4. 完善的监控功能
- 提供 HTTP 管理端点
- 支持 Spring Boot Actuator
- 实时状态和指标监控

## 快速开始

### 1. 启用熔断器

在 `application.properties` 中添加配置：

```properties
# 启用熔断器
leixiaoshuai.easy.rpc.circuit-breaker.enabled=true

# 选择熔断器类型（hystrix 或 resilience4j）
leixiaoshuai.easy.rpc.circuit-breaker.type=hystrix

# 失败率阈值 50%
leixiaoshuai.easy.rpc.circuit-breaker.failure-rate-threshold=50

# 最小请求数量阈值
leixiaoshuai.easy.rpc.circuit-breaker.minimum-number-of-calls=10
```

### 2. 使用示例

```java
@Service
public class UserService {
    
    @ServiceReference
    private HelloService helloService; // 自动应用熔断保护
    
    public String greetUser(String name) {
        // 调用会自动被熔断器保护
        return helloService.sayHello(name);
    }
}
```

## 详细配置

### 基础配置参数

| 参数 | 说明 | 默认值 | 范围 |
|------|------|--------|------|
| `enabled` | 是否启用熔断器 | `false` | `true/false` |
| `type` | 熔断器类型 | `hystrix` | `hystrix/resilience4j` |
| `failure-rate-threshold` | 失败率阈值（%） | `50` | `0-100` |
| `minimum-number-of-calls` | 最小请求数量阈值 | `10` | `> 0` |
| `sliding-window-size` | 滑动窗口大小（秒） | `60` | `> 0` |
| `permitted-number-of-calls-in-half-open-state` | 半开状态允许请求数 | `3` | `> 0` |
| `wait-duration-in-open-state` | 开启状态等待时间（毫秒） | `30000` | `> 0` |
| `slow-call-duration-threshold` | 慢调用阈值（毫秒） | `5000` | `> 0` |
| `slow-call-rate-threshold` | 慢调用率阈值（%） | `50` | `0-100` |

### 完整配置示例

```properties
# 启用熔断器
leixiaoshuai.easy.rpc.circuit-breaker.enabled=true
leixiaoshuai.easy.rpc.circuit-breaker.type=hystrix

# 熔断条件配置
leixiaoshuai.easy.rpc.circuit-breaker.failure-rate-threshold=60
leixiaoshuai.easy.rpc.circuit-breaker.slow-call-rate-threshold=80
leixiaoshuai.easy.rpc.circuit-breaker.minimum-number-of-calls=20

# 窗口配置
leixiaoshuai.easy.rpc.circuit-breaker.sliding-window-size=120

# 状态转换配置
leixiaoshuai.easy.rpc.circuit-breaker.permitted-number-of-calls-in-half-open-state=5
leixiaoshuai.easy.rpc.circuit-breaker.wait-duration-in-open-state=60000

# 慢调用配置
leixiaoshuai.easy.rpc.circuit-breaker.slow-call-duration-threshold=3000

# 启用管理端点
leixiaoshuai.easy.rpc.circuit-breaker.management.enabled=true
```

## 监控和管理

### 1. HTTP 管理端点

启用管理端点后，可以通过以下 HTTP 接口管理熔断器：

#### 查询所有熔断器状态
```bash
GET /rpc/circuit-breakers
```

#### 查询指定服务熔断器状态
```bash
GET /rpc/circuit-breakers/{serviceName}
```

#### 重置指定服务熔断器
```bash
POST /rpc/circuit-breakers/{serviceName}/reset
```

#### 重置所有熔断器
```bash
POST /rpc/circuit-breakers/reset
```

#### 手动转换熔断器状态
```bash
POST /rpc/circuit-breakers/{serviceName}/transition
Content-Type: application/json

{
  "state": "OPEN"
}
```

### 2. Spring Boot Actuator 支持

如果项目中集成了 Spring Boot Actuator，可以通过以下端点查看熔断器信息：

```bash
GET /actuator/circuit-breakers
```

### 3. 指标监控

熔断器提供丰富的指标信息：

- **总调用次数**：`totalCalls`
- **成功调用次数**：`successfulCalls`
- **失败调用次数**：`failedCalls`
- **慢调用次数**：`slowCalls`
- **被拒绝调用次数**：`notPermittedCalls`
- **失败率**：`failureRate`
- **慢调用率**：`slowCallRate`
- **平均响应时间**：`averageResponseTime`

## 熔断器类型对比

### Hystrix 风格
- **适用场景**：高并发、对实时性要求较高的场景
- **统计方式**：基于滑动时间窗口
- **优点**：响应速度快，实时性好
- **缺点**：内存占用相对较高

### Resilience4j 风格
- **适用场景**：对精确统计要求较高的场景
- **统计方式**：基于固定数量的调用窗口
- **优点**：统计精确，内存占用较低
- **缺点**：可能存在统计延迟

## 最佳实践

### 1. 参数调优建议

- **失败率阈值**：建议设置为 50%-70%，过低容易误触发，过高保护效果不佳
- **最小请求数量**：建议设置为 10-20，确保有足够的样本进行统计
- **滑动窗口大小**：建议设置为 60-120 秒，平衡实时性和稳定性
- **等待时间**：建议设置为 30-60 秒，给服务足够的恢复时间

### 2. 监控告警

建议对以下指标设置监控告警：
- 熔断器状态变化
- 失败率超过阈值
- 慢调用率超过阈值
- 被拒绝调用数量异常增长

### 3. 服务治理

- 结合服务降级策略，在熔断触发时提供备用方案
- 定期分析熔断器指标，优化服务性能
- 在服务发布时注意熔断器状态，避免误触发

## 故障排查

### 1. 常见问题

**问题**：熔断器没有生效
- 检查 `enabled` 配置是否为 `true`
- 确认请求数量是否达到 `minimum-number-of-calls` 阈值
- 查看失败率是否达到 `failure-rate-threshold` 阈值

**问题**：熔断器过于敏感
- 适当提高 `failure-rate-threshold`
- 增加 `minimum-number-of-calls`
- 延长 `sliding-window-size`

**问题**：熔断器恢复过慢
- 减少 `wait-duration-in-open-state`
- 增加 `permitted-number-of-calls-in-half-open-state`

### 2. 调试技巧

- 启用 DEBUG 日志查看详细的熔断器事件
- 使用管理端点实时查看熔断器状态
- 通过指标监控分析调用模式

## 扩展开发

### 1. 自定义事件监听器

```java
@Component
public class CustomCircuitBreakerEventListener implements CircuitBreakerEventListener {
    
    @Override
    public void onEvent(CircuitBreakerEvent event) {
        // 自定义事件处理逻辑
        // 例如：发送告警、记录到数据库等
    }
}
```

### 2. 自定义熔断器实现

```java
public class CustomCircuitBreaker extends AbstractCircuitBreaker {
    
    public CustomCircuitBreaker(String name, CircuitBreakerConfig config) {
        super(name, config);
    }
    
    @Override
    protected boolean isCallPermitted() {
        // 自定义调用许可逻辑
        return true;
    }
    
    @Override
    protected void onCallResult(boolean success, long duration) {
        // 自定义结果处理逻辑
    }
}
```

## 总结

Easy RPC 的熔断机制提供了完善的服务保护功能，通过合理的配置和监控，可以大大提高分布式系统的稳定性和可用性。建议在生产环境中根据实际业务场景调优参数，并建立完善的监控告警机制。


