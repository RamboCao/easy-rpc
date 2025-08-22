package com.leixiaoshuai.easyrpc.server.network;

import com.leixiaoshuai.easyrpc.enums.CompressType;
import com.leixiaoshuai.easyrpc.enums.SerializationType;
import com.leixiaoshuai.easyrpc.serialization.RpcConstants;
import com.leixiaoshuai.easyrpc.serialization.RpcMessage;
import com.leixiaoshuai.easyrpc.serialization.RpcRequest;
import com.leixiaoshuai.easyrpc.serialization.RpcResponse;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.ChannelHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Customize the ChannelHandler of the server to process the data sent by the client.
 * <p>
 * If inheriting from SimpleChannelInboundHandler, you don't need to consider ByteBuf release,
 * {@link SimpleChannelInboundHandler} internal channelRead method will release ByteBuf for you,
 * avoiding possible memory leak problems.
 *
 * @author Caolp
 */
@Component
@Slf4j
@ChannelHandler.Sharable
public class NettyRpcServerHandler extends ChannelInboundHandlerAdapter {

    @Autowired
    private RpcRequestHandler rpcRequestHandler;
    
    // 业务处理线程池 - 避免阻塞Netty I/O线程
    private final ExecutorService businessExecutor = new ThreadPoolExecutor(
        10, // 核心线程数
        20, // 最大线程数
        60L, TimeUnit.SECONDS, // 空闲线程存活时间
        new LinkedBlockingQueue<>(1000), // 任务队列
        r -> {
            Thread thread = new Thread(r, "rpc-business-" + System.currentTimeMillis());
            thread.setDaemon(true);
            return thread;
        }
    );

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        try {
            log.info("=== SERVER RECEIVED MESSAGE ===");
            log.info("Message class: {}", msg.getClass().getName());
            log.info("Channel: {}", ctx.channel().remoteAddress());
            if (msg instanceof RpcMessage) {
                RpcMessage receivedMessage = (RpcMessage) msg;
                log.debug("server receive msg: [{}] from channel: {}", String.valueOf(receivedMessage.getRequestId()), ctx.channel().remoteAddress());
                
                // Handle RPC request - 异步处理，避免阻塞I/O线程
                RpcRequest rpcRequest = (RpcRequest) receivedMessage.getData();
                log.info("Received RPC request {}, submitting to business thread pool", rpcRequest.toString());
                
                // 提交到业务线程池异步处理
                businessExecutor.submit(() -> {
                    processRpcRequest(ctx, rpcRequest, receivedMessage.getRequestId());
                });
                
                // 立即返回，不阻塞I/O线程
                return;
            } else {
                log.warn("Received unknown message type: {} from channel: {}", msg.getClass(), ctx.channel().remoteAddress());
            }
        } catch (Exception e) {
            log.error("Unexpected error in channelRead from channel: {}", ctx.channel().remoteAddress(), e);
        } finally {
            //Ensure that ByteBuf is released, otherwise there may be memory leaks
            ReferenceCountUtil.release(msg);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleState state = ((IdleStateEvent) evt).state();
            if (state == IdleState.READER_IDLE) {
                log.info("Client idle timeout detected, closing connection to: {}", ctx.channel().remoteAddress());
                ctx.close();
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Exception caught in server handler for channel {}", ctx.channel().remoteAddress(), cause);
        ctx.close();
    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        log.info("New client connected: {}", ctx.channel().remoteAddress());
        super.channelActive(ctx);
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        log.info("Client disconnected: {}", ctx.channel().remoteAddress());
        super.channelInactive(ctx);
    }
    
    /**
     * 在业务线程池中处理RPC请求
     */
    private void processRpcRequest(ChannelHandlerContext ctx, RpcRequest rpcRequest, String requestId) {
        RpcMessage rpcMessage = new RpcMessage();
        rpcMessage.setCodec(SerializationType.HESSIAN.getCode());
        rpcMessage.setCompress(CompressType.GZIP.getCode());
        rpcMessage.setRequestId(requestId);
        rpcMessage.setMessageType(RpcConstants.RESPONSE_TYPE);
        
        try {
            log.info("Processing RPC request {} in business thread", rpcRequest.toString());
            
            // Execute the target method (the method the client needs to execute) and return the method result
            Object result = rpcRequestHandler.handle(rpcRequest);
            log.info("RPC method execution completed for requestId: {}", requestId);
            
            // 检查通道状态
            if (ctx.channel().isActive() && ctx.channel().isWritable()) {
                RpcResponse<Object> rpcResponse = RpcResponse.success(result, rpcRequest.getRequestId());
                rpcMessage.setData(rpcResponse);
            } else {
                RpcResponse<Object> rpcResponse = RpcResponse.fail();
                rpcResponse.setRequestId(rpcRequest.getRequestId());
                rpcMessage.setData(rpcResponse);
                log.error("Channel not writable, dropping response for requestId: {}, channel: {}", 
                        requestId, ctx.channel().remoteAddress());
            }
        } catch (Exception e) {
            log.error("Error processing RPC request with requestId: {}", requestId, e);
            
            // Create error response
            RpcResponse<Object> errorResponse = RpcResponse.fail();
            errorResponse.setRequestId(requestId);
            errorResponse.setMessage("Server processing error: " + e.getMessage());
            rpcMessage.setData(errorResponse);
        }
        
        // Send response back to client
        ctx.writeAndFlush(rpcMessage).addListener((ChannelFutureListener) future -> {
            if (future.isSuccess()) {
                log.debug("RPC response sent successfully for requestId: {}", requestId);
            } else {
                log.error("Failed to send RPC response for requestId: {}, channel: {}", 
                        requestId, ctx.channel().remoteAddress());
                log.error("Cause: {}", future.cause().getMessage());
                future.channel().close();
            }
        });
    }
}
