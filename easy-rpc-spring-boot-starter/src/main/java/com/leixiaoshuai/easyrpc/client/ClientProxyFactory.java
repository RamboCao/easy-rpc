package com.leixiaoshuai.easyrpc.client;

import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreaker;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerConfig;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerManager;
import com.leixiaoshuai.easyrpc.circuitbreaker.CircuitBreakerType;
import com.leixiaoshuai.easyrpc.resilience4j.RpcResilience4jConfig;
import com.leixiaoshuai.easyrpc.resilience4j.RpcResilience4jManager;
import com.leixiaoshuai.easyrpc.client.discovery.ServiceDiscovery;
import com.leixiaoshuai.easyrpc.client.network.RpcClient;
import com.leixiaoshuai.easyrpc.common.ServiceInterfaceInfo;
import com.leixiaoshuai.easyrpc.enums.CompressType;
import com.leixiaoshuai.easyrpc.enums.SerializationType;
import com.leixiaoshuai.easyrpc.exception.RpcException;
import com.leixiaoshuai.easyrpc.property.RpcProperties;
import com.leixiaoshuai.easyrpc.serialization.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Random;
import java.util.UUID;

/**
 * 被 @ServiceReference 注解标记的接口变量，会自动注入一个代理对象；
 * 在调用方法时会自动执行代理对象的 invoke 方法
 *
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/30
 */
@Component
public class ClientProxyFactory {
    private static final Logger logger = LoggerFactory.getLogger(ClientProxyFactory.class);

    @Autowired
    private ServiceDiscovery serviceDiscovery;

    @Autowired
    private RpcClient rpcClient;
    
    @Autowired
    private CircuitBreakerManager circuitBreakerManager;
    
    @Autowired
    private RpcResilience4jManager resilience4jManager;
    
    @Autowired
    private RpcProperties rpcProperties;

    /**
     * 获取代理对象，绑定 invoke 行为
     *
     * @param clazz 接口 class 对象
     * @param <T>   类型
     * @return 代理对象
     */
    @SuppressWarnings("unchecked")
    public <T> T getProxyInstance(Class<T> clazz) {
        return (T) Proxy.newProxyInstance(clazz.getClassLoader(), new Class[]{clazz}, new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                // 第一步：通过服务发现机制选择一个服务提供者暴露的服务
                String serviceName = clazz.getName();
                ServiceInterfaceInfo serviceInterfaceInfo = serviceDiscovery.selectOneInstance(serviceName);
                logger.info("Rpc server instance list: {}", serviceInterfaceInfo);
                if (serviceInterfaceInfo == null) {
                    throw new RpcException("No rpc servers found.");
                }

                // 第二步：构造 rpc 请求对象
                final RpcRequest rpcRequest = new RpcRequest();
                rpcRequest.setRequestId(UUID.randomUUID().toString());
                rpcRequest.setServiceName(serviceName);
                rpcRequest.setMethodName(method.getName());
                rpcRequest.setParameterTypes(method.getParameterTypes());
                rpcRequest.setParameters(args);

                // 第三步：使用 Resilience4j 执行保护调用（限流 + 熔断 + 重试）
                return executeProtectedRpcCall(serviceName, rpcRequest, serviceInterfaceInfo);
            }
        });
    }
    
    /**
     * 执行带有完整保护的 RPC 调用
     * 集成限流、熔断、重试等机制
     * 
     * @param serviceName 服务名称
     * @param rpcRequest RPC 请求
     * @param serviceInterfaceInfo 服务接口信息
     * @return 调用结果
     */
    @SuppressWarnings("unchecked")
    private Object executeProtectedRpcCall(String serviceName, RpcRequest rpcRequest, ServiceInterfaceInfo serviceInterfaceInfo) {
        // 构建 Resilience4j 配置
        RpcResilience4jConfig config = buildResilience4jConfig(serviceName);
        
        // 使用 Resilience4j 执行保护调用
        return resilience4jManager.executeProtectedCall(serviceName, config, () -> {
            try {
                // 执行实际的 RPC 调用
                RpcResponse<Object> rpcResponse = (RpcResponse<Object>) rpcClient.sendMessage(rpcRequest, serviceInterfaceInfo);
                
                // 处理响应
                if (rpcResponse.getException() != null) {
                    throw rpcResponse.getException();
                }
                
                logger.debug("RPC call to [{}#{}] succeeded", serviceName, rpcRequest.getMethodName());
                return rpcResponse.getRetValue();
                
            } catch (Exception e) {
                logger.error("RPC call to [{}#{}] failed", serviceName, rpcRequest.getMethodName());
                // 直接重新抛出原始异常，保持异常类型信息
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                } else {
                    throw new RuntimeException("RPC call failed", e);
                }
            }
        });
    }
    
    /**
     * 构建 Resilience4j 配置
     * 
     * @param serviceName 服务名称
     * @return Resilience4j 配置
     */
    private RpcResilience4jConfig buildResilience4jConfig(String serviceName) {
        // 可以根据服务名称或配置文件来定制配置
        RpcResilience4jConfig.RpcResilience4jConfigBuilder builder = RpcResilience4jConfig.builder()
                .serviceName(serviceName);
        
        // 从配置文件读取配置（如果有的话）
        if (rpcProperties.getResilience4j() != null) {
            RpcProperties.Resilience4jProperties r4jProps = rpcProperties.getResilience4j();
            
            // 限流配置
            if (r4jProps.getRateLimiter() != null) {
                builder.rateLimiterEnabled(r4jProps.getRateLimiter().isEnabled())
                       .rateLimiterLimitForPeriod(r4jProps.getRateLimiter().getLimitForPeriod())
                       .rateLimiterLimitRefreshPeriod(r4jProps.getRateLimiter().getLimitRefreshPeriod())
                       .rateLimiterTimeoutDuration(r4jProps.getRateLimiter().getTimeoutDuration());
            }
            
            // 熔断配置
            if (r4jProps.getCircuitBreaker() != null) {
                builder.circuitBreakerEnabled(r4jProps.getCircuitBreaker().isEnabled())
                       .circuitBreakerFailureRateThreshold(r4jProps.getCircuitBreaker().getFailureRateThreshold())
                       .circuitBreakerSlidingWindowSize(r4jProps.getCircuitBreaker().getSlidingWindowSize())
                       .circuitBreakerMinimumNumberOfCalls(r4jProps.getCircuitBreaker().getMinimumNumberOfCalls())
                       .circuitBreakerWaitDurationInOpenState(r4jProps.getCircuitBreaker().getWaitDurationInOpenState());
            }
            
            // 重试配置
            if (r4jProps.getRetry() != null) {
                builder.retryEnabled(r4jProps.getRetry().isEnabled())
                       .retryMaxAttempts(r4jProps.getRetry().getMaxAttempts())
                       .retryWaitDuration(r4jProps.getRetry().getWaitDuration());
            }
        }
        
        return builder.build();
    }
    
    /**
     * 获取或创建服务的熔断器（兼容旧版本）
     * 
     * @param serviceName 服务名称
     * @return 熔断器实例
     */
    @Deprecated
    private CircuitBreaker getOrCreateCircuitBreaker(String serviceName) {
        // 从配置中获取熔断器类型和配置
        CircuitBreakerType type = CircuitBreakerType.fromName(
            rpcProperties.getCircuitBreaker() != null ? 
            rpcProperties.getCircuitBreaker().getType() : "hystrix"
        );
        
        CircuitBreakerConfig config = buildCircuitBreakerConfig();
        
        return circuitBreakerManager.getOrCreate(serviceName, type, config);
    }
    
    /**
     * 构建熔断器配置（兼容旧版本）
     * 
     * @return 熔断器配置
     */
    @Deprecated
    private CircuitBreakerConfig buildCircuitBreakerConfig() {
        CircuitBreakerConfig.CircuitBreakerConfigBuilder builder = CircuitBreakerConfig.builder();
        
        if (rpcProperties.getCircuitBreaker() != null) {
            RpcProperties.CircuitBreakerProperties cbProps = rpcProperties.getCircuitBreaker();
            
            builder.enabled(cbProps.isEnabled())
                   .failureRateThreshold(cbProps.getFailureRateThreshold())
                   .minimumNumberOfCalls(cbProps.getMinimumNumberOfCalls())
                   .slidingWindowSize(cbProps.getSlidingWindowSize())
                   .permittedNumberOfCallsInHalfOpenState(cbProps.getPermittedNumberOfCallsInHalfOpenState())
                   .waitDurationInOpenState(cbProps.getWaitDurationInOpenState())
                   .slowCallDurationThreshold(cbProps.getSlowCallDurationThreshold())
                   .slowCallRateThreshold(cbProps.getSlowCallRateThreshold());
        }
        
        return builder.build();
    }

}
