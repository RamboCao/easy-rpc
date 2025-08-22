# RPC 重试机制中 RequestId 生成策略分析

## 问题背景

在 RPC 重试机制中，为什么要为每次重试生成新的 requestId，而不是简单地捕获异常进行重试？

## 核心原因分析

### 1. 异步处理机制

```java
// 当前实现
CompletableFuture<RpcResponse<Object>> resultFuture = new CompletableFuture<>();
PENDING_FUTURES.put(newRequestId, resultFuture);  // 使用新ID存储Future

// 如果使用相同ID会发生什么？
PENDING_FUTURES.put(sameRequestId, firstFuture);   // 第一次请求
PENDING_FUTURES.put(sameRequestId, secondFuture);  // 重试时覆盖了第一次！
```

**问题**：第一次请求的响应可能会被重试请求的响应覆盖，导致响应混乱。

### 2. 网络延迟和重复请求

```java
// 时间线示例
t1: 发送请求 requestId="123"           (网络延迟，还在传输中)
t2: 第一次请求超时，开始重试
t3: 重试发送相同requestId="123"        (重复请求！)
t4: 服务端收到第一个请求 "123"
t5: 服务端收到第二个请求 "123"          (重复处理)
```

**问题**：服务端可能会处理重复请求，导致业务逻辑错误。

### 3. 链路追踪和调试

```java
// 当前实现：清晰的重试链路
requestId: "user-service-abc123"                    // 原始请求
requestId: "user-service-abc123-1640995200000"      // 第一次重试  
requestId: "user-service-abc123-1640995201000"      // 第二次重试

// 如果使用相同ID：无法区分重试
requestId: "user-service-abc123"                    // 原始请求
requestId: "user-service-abc123"                    // 重试（无法区分）
requestId: "user-service-abc123"                    // 重试（无法区分）
```

## 设计对比

### 方案A：异常捕获重试（问题方案）

```java
public Object sendMessage(RpcRequest request) {
    for (int i = 0; i < maxRetries; i++) {
        try {
            return doSendMessage(request);  // 使用相同requestId
        } catch (Exception e) {
            if (i == maxRetries - 1) throw e;
            Thread.sleep(retryDelay);
        }
    }
}
```

**问题**：
- 异步响应无法正确处理
- 并发情况下响应混乱
- 无法区分重试链路

### 方案B：新RequestId重试（当前方案）

```java
public Object sendMessage(RpcRequest request) {
    String originalId = request.getRequestId();
    String newId = originalId + "-" + System.nanoTime();
    request.setRequestId(newId);
    
    try {
        // 使用新ID进行异步调用
        CompletableFuture<RpcResponse> future = new CompletableFuture<>();
        PENDING_FUTURES.put(newId, future);
        
        // 发送请求...
        return future.get(timeout, TimeUnit.SECONDS);
    } finally {
        request.setRequestId(originalId);  // 恢复原ID供重试使用
    }
}
```

**优势**：
- 每次重试都是独立的请求
- 异步响应正确匹配
- 清晰的重试链路追踪

## 实际场景示例

### 场景：用户服务调用订单服务

```java
// 业务调用
@RpcReference
private OrderService orderService;

public void createOrder() {
    try {
        Order order = orderService.createOrder(orderRequest);  // 可能重试
    } catch (Exception e) {
        // 处理最终失败
    }
}
```

### 内部执行流程

```
1. 生成原始requestId: "order-service-abc123"
2. 第一次调用失败，Resilience4j触发重试
3. 生成新requestId: "order-service-abc123-1640995200000"
4. 第二次调用失败，继续重试
5. 生成新requestId: "order-service-abc123-1640995201000" 
6. 第三次调用成功
```

### 日志追踪效果

```
[INFO] RPC call started: requestId=order-service-abc123
[WARN] RPC Retry [order-service] attempt failed (attempt: 1, error: Connection timeout)
[DEBUG] Generated retry requestId: order-service-abc123-1640995200000
[WARN] RPC Retry [order-service] attempt failed (attempt: 2, error: Connection timeout)  
[DEBUG] Generated retry requestId: order-service-abc123-1640995201000
[INFO] RPC Retry [order-service] succeeded (attempts: 3)
```

## 总结

生成新的 requestId 是为了：

1. **保证异步调用的正确性** - 避免响应匹配错误
2. **防止重复请求** - 每次重试都是独立请求
3. **支持链路追踪** - 清晰区分每次重试尝试
4. **提高并发安全性** - 避免多线程下的状态混乱

这是一个经过深思熟虑的设计决策，确保了 RPC 重试机制在复杂网络环境下的可靠性。
