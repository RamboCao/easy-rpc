# 熔断器状态转换图

```mermaid
stateDiagram-v2
    [*] --> CLOSED: Initialize
    
    CLOSED --> OPEN: Failure Rate >= Threshold<br/>OR<br/>Slow Call Rate >= Threshold
    CLOSED --> CLOSED: Calls within normal range
    
    OPEN --> HALF_OPEN: Wait Duration Elapsed
    OPEN --> OPEN: Reject all calls
    
    HALF_OPEN --> CLOSED: All test calls succeed
    HALF_OPEN --> OPEN: Any test call fails
    HALF_OPEN --> HALF_OPEN: Test calls in progress
    
    note right of CLOSED
        State: CLOSED
        - Allow all calls
        - Collect metrics
        - Monitor failure rate
    end note
    
    note right of OPEN
        State: OPEN
        - Reject all calls immediately
        - Return CircuitBreakerException
        - Wait for recovery time
    end note
    
    note right of HALF_OPEN
        State: HALF_OPEN
        - Allow limited test calls
        - Monitor test call results
        - Decide next state transition
    end note
```

## 状态说明

### CLOSED (关闭状态)
- **行为**: 允许所有请求通过
- **监控**: 收集调用指标，监控失败率和慢调用率
- **转换条件**: 
  - 当失败率 >= 配置阈值时，转换到 OPEN 状态
  - 当慢调用率 >= 配置阈值时，转换到 OPEN 状态

### OPEN (开启状态)
- **行为**: 立即拒绝所有请求，抛出 CircuitBreakerException
- **目的**: 快速失败，避免对已经出问题的服务继续施加压力
- **转换条件**: 等待配置的恢复时间后，转换到 HALF_OPEN 状态

### HALF_OPEN (半开状态)
- **行为**: 允许有限数量的测试请求通过
- **目的**: 探测服务是否已经恢复正常
- **转换条件**: 
  - 如果所有测试请求都成功，转换到 CLOSED 状态
  - 如果任何测试请求失败，立即转换回 OPEN 状态

## 配置参数影响

### 失败率阈值 (failure-rate-threshold)
- 控制从 CLOSED 到 OPEN 的转换
- 当失败率达到此阈值时触发熔断

### 最小请求数 (minimum-number-of-calls)
- 在评估失败率之前需要的最小请求数
- 避免因为少量请求就触发熔断

### 等待时间 (wait-duration-in-open-state)
- OPEN 状态下等待多长时间后转换到 HALF_OPEN
- 给服务恢复的时间

### 半开状态请求数 (permitted-number-of-calls-in-half-open-state)
- HALF_OPEN 状态下允许的测试请求数量
- 用于判断服务是否恢复正常

### 慢调用阈值 (slow-call-duration-threshold)
- 定义什么是慢调用
- 超过此时间的调用被认为是慢调用

### 慢调用率阈值 (slow-call-rate-threshold)
- 控制基于慢调用率的熔断
- 当慢调用率达到此阈值时触发熔断



