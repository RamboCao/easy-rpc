package com.leixiaoshuai.easyrpc.client.network;

import com.leixiaoshuai.easyrpc.enums.CompressType;


import com.leixiaoshuai.easyrpc.serialization.RpcConstants;
import com.leixiaoshuai.easyrpc.serialization.RpcMessage;
import com.leixiaoshuai.easyrpc.serialization.RpcResponse;
import io.netty.channel.*;

import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端消息处理器
 * @author Caolp
 */
@Slf4j
public class NettyRpcClientHandler extends ChannelInboundHandlerAdapter {

    private final ConcurrentHashMap<String, CompletableFuture<RpcResponse<Object>>> pendingFutures;

    public NettyRpcClientHandler(ConcurrentHashMap<String, CompletableFuture<RpcResponse<Object>>> pendingFutures) {
        this.pendingFutures = pendingFutures;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        log.debug("NettyRpcClientHandler.channelRead called with msg: {}", msg.getClass().getSimpleName());
        try {
            if (!(msg instanceof RpcMessage)) {
                log.warn("Received non-RpcMessage: {}", msg.getClass());
                return;
            }

            RpcMessage receivedMessage = (RpcMessage) msg;
            byte messageType = receivedMessage.getMessageType();
            log.debug("Received message type: {}, requestId: {}", messageType, receivedMessage.getRequestId());
            
            if (messageType == RpcConstants.RESPONSE_TYPE) {
                log.debug("Processing RPC response for requestId: {}", receivedMessage.getRequestId());
                handleRpcResponse((RpcResponse<Object>) receivedMessage.getData());
            } else {
                log.warn("Unknown message type: {}", messageType);
            }
            
        } catch (Exception e) {
            log.error("Error processing message", e);
        } finally {
            ReferenceCountUtil.release(msg);
        }
    }

    private void handleRpcResponse(RpcResponse<Object> rpcResponse) {
        String requestId = rpcResponse.getRequestId();
        log.debug("Handling RPC response for requestId: {}", requestId);
        CompletableFuture<RpcResponse<Object>> future = pendingFutures.remove(requestId);
        
        if (future == null) {
            log.warn("No pending future found for requestId: {}", requestId);
            return;
        }
        
        if (isSuccessResponse(rpcResponse)) {
            log.debug("RPC response success for requestId: {}", requestId);
            future.complete(rpcResponse);
        } else {
            String errorMsg = "RPC call failed: " + rpcResponse.getMessage();
            log.warn("RPC response failed for requestId: {}, error: {}", requestId, errorMsg);
            future.completeExceptionally(new RuntimeException(errorMsg));
        }
    }
    
    private boolean isSuccessResponse(RpcResponse<Object> rpcResponse) {
        return (rpcResponse.getCode() != null && rpcResponse.getCode() == 200) || 
               "200".equals(rpcResponse.getStatus());
    }



    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Client handler exception", cause);
        ctx.close();
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        log.warn("Channel inactive: {}, pending futures count: {}", ctx.channel().remoteAddress(), pendingFutures.size());
        
        // 清理所有待处理的请求
        if (!pendingFutures.isEmpty()) {
            RuntimeException exception = new RuntimeException("Connection lost");
            pendingFutures.values().forEach(future -> {
                if (!future.isDone()) {
                    future.completeExceptionally(exception);
                }
            });
            pendingFutures.clear();
            log.debug("Cleared all pending futures due to connection loss");
        }
        super.channelInactive(ctx);
    }
}