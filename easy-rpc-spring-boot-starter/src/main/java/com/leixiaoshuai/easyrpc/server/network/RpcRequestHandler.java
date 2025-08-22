package com.leixiaoshuai.easyrpc.server.network;

import com.leixiaoshuai.easyrpc.common.ServiceInterfaceInfo;
import com.leixiaoshuai.easyrpc.exception.RpcException;
import com.leixiaoshuai.easyrpc.serialization.RpcRequest;
import com.leixiaoshuai.easyrpc.server.registry.ServiceRegistry;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * @author Caolp
 */
@Component
@Slf4j
public class RpcRequestHandler {

    @Autowired
    private ServiceRegistry serviceRegistry;

    @SneakyThrows
    public Object handle(RpcRequest rpcRequest) {
        String serviceName = rpcRequest.getServiceName();
        ServiceInterfaceInfo serviceInterfaceInfo = serviceRegistry.getRegisteredObj(serviceName);
        return invokeTargetMethod(rpcRequest, serviceInterfaceInfo.getObj());
    }

    private Object invokeTargetMethod(RpcRequest rpcRequest, Object service){
        Object result = null;
        try {
            Method method = service.getClass().getMethod(rpcRequest.getMethodName(), rpcRequest.getParameterTypes());
            result = method.invoke(service, rpcRequest.getParameters());
            // Service method invoked successfully (no logging needed for normal operation)
        } catch (NoSuchMethodException | IllegalArgumentException | InvocationTargetException | IllegalAccessException e) {
            throw new RpcException(e.getMessage());
        }
        return result;
    }

}
