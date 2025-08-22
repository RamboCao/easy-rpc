# 熔断器架构图

```mermaid
graph TB
    subgraph "Client Application"
        A[Client Code] --> B[ClientProxyFactory]
        B --> C[Dynamic Proxy]
    end
    
    subgraph "Circuit Breaker Layer"
        C --> D[CircuitBreakerManager]
        D --> E{Circuit Breaker<br/>Type?}
        E -->|Hystrix| F[HystrixCircuitBreaker]
        E -->|Resilience4j| G[Resilience4jCircuitBreaker]
        
        F --> H[Sliding Window<br/>Statistics]
        G --> I[Count Window<br/>Statistics]
    end
    
    subgraph "RPC Layer"
        F --> J[NettyRpcClient]
        G --> J
        J --> K[Network Call]
    end
    
    subgraph "Remote Service"
        K --> L[RPC Server]
        L --> M[Service Implementation]
    end
    
    subgraph "Monitoring & Management"
        D --> N[CircuitBreakerEventListener]
        N --> O[Logging & Alerts]
        D --> P[CircuitBreakerController]
        P --> Q[HTTP Management API]
        D --> R[ActuatorEndpoint]
        R --> S[Health Checks]
    end
    
    subgraph "Configuration"
        T[RpcProperties] --> D
        T --> U[CircuitBreakerConfig]
        U --> F
        U --> G
    end
    
    style A fill:#e1f5fe
    style D fill:#f3e5f5
    style F fill:#fff3e0
    style G fill:#fff3e0
    style J fill:#e8f5e8
    style L fill:#ffebee
    style N fill:#fce4ec
    style T fill:#f1f8e9
```

## 架构说明

### 客户端应用层 (Client Application)
- **Client Code**: 业务代码，使用 `@ServiceReference` 注解注入远程服务
- **ClientProxyFactory**: 客户端代理工厂，负责创建服务代理
- **Dynamic Proxy**: 动态代理，拦截方法调用并应用熔断逻辑

### 熔断器层 (Circuit Breaker Layer)
- **CircuitBreakerManager**: 熔断器管理器，管理所有熔断器实例
- **HystrixCircuitBreaker**: Hystrix 风格熔断器实现
- **Resilience4jCircuitBreaker**: Resilience4j 风格熔断器实现
- **Sliding Window Statistics**: 滑动窗口统计
- **Count Window Statistics**: 计数窗口统计

### RPC 层 (RPC Layer)
- **NettyRpcClient**: Netty 客户端，负责网络通信
- **Network Call**: 网络调用

### 远程服务层 (Remote Service)
- **RPC Server**: RPC 服务器
- **Service Implementation**: 具体服务实现

### 监控管理层 (Monitoring & Management)
- **CircuitBreakerEventListener**: 事件监听器
- **Logging & Alerts**: 日志和告警
- **CircuitBreakerController**: HTTP 管理接口
- **ActuatorEndpoint**: Spring Boot Actuator 端点

### 配置层 (Configuration)
- **RpcProperties**: RPC 配置属性
- **CircuitBreakerConfig**: 熔断器配置



