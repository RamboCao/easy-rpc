package com.leixiaoshuai.easyrpc.client.network;

import com.leixiaoshuai.easyrpc.codec.RpcMessageDecoder;
import com.leixiaoshuai.easyrpc.codec.RpcMessageEncoder;
import com.leixiaoshuai.easyrpc.common.ServiceInterfaceInfo;
import com.leixiaoshuai.easyrpc.compress.Compress;
import com.leixiaoshuai.easyrpc.enums.CompressType;
import com.leixiaoshuai.easyrpc.enums.SerializationType;
import com.leixiaoshuai.easyrpc.serialization.RpcConstants;
import com.leixiaoshuai.easyrpc.serialization.RpcMessage;
import com.leixiaoshuai.easyrpc.serialization.RpcRequest;
import com.leixiaoshuai.easyrpc.serialization.RpcResponse;
import com.leixiaoshuai.easyrpc.serialization.Serializer;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * @Description 使用 Netty 实现网络客户端消息发送
 * @Author 雷小帅（公众号：爱笑的架构师）
 * @Date 2021/11/25
 */
@Slf4j
@Component
public class NettyRpcClient implements RpcClient, InitializingBean, DisposableBean {

    private final EventLoopGroup eventLoopGroup;
    private final Bootstrap bootstrap;
    private final Serializer serializer;
    private final Compress compress;
    
    // 存储等待响应的 Future
    private static final ConcurrentHashMap<String, CompletableFuture<RpcResponse<Object>>> PENDING_FUTURES = new ConcurrentHashMap<>();
    
    // 简单的连接缓存
    private static final ConcurrentHashMap<String, Channel> CHANNEL_CACHE = new ConcurrentHashMap<>();
    
    // 基本配置
    private static final int CONNECTION_TIMEOUT_MS = 5000;
    private static final int REQUEST_TIMEOUT_SECONDS = 30; // 30秒合理超时时间

    @Autowired
    public NettyRpcClient(Serializer serializer, Compress compress){
        this.serializer = serializer;
        this.compress = compress;
        
        eventLoopGroup = new NioEventLoopGroup();
        bootstrap = new Bootstrap();
        bootstrap.group(eventLoopGroup)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECTION_TIMEOUT_MS)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ChannelPipeline p = ch.pipeline();
                        log.debug("Initializing client channel pipeline");
                        p.addLast(new RpcMessageEncoder(serializer, compress));
                        p.addLast(new RpcMessageDecoder(serializer, compress));
                        p.addLast(new NettyRpcClientHandler(PENDING_FUTURES));
                        log.debug("Client channel pipeline initialized");
                    }
                });
    }

    @Override
    public Object sendMessage(RpcRequest rpcRequest, ServiceInterfaceInfo serviceInterfaceInfo) throws InterruptedException {
        // 为了支持重试机制，每次调用都生成新的requestId
        String originalRequestId = rpcRequest.getRequestId();
        String newRequestId = originalRequestId + "-" + System.nanoTime();
        rpcRequest.setRequestId(newRequestId);

        CompletableFuture<RpcResponse<Object>> resultFuture = new CompletableFuture<>();
        PENDING_FUTURES.put(newRequestId, resultFuture);
        log.debug("Added future to pending map for requestId: {}", newRequestId);
        
        try {
            Channel channel = getChannel(serviceInterfaceInfo.getIp(), serviceInterfaceInfo.getPort());
            log.debug("Got channel: {}, active: {}", channel.id(), channel.isActive());
            
            if (!channel.isActive()) {
                throw new IllegalStateException("Channel is not active");
            }
            
            RpcMessage rpcMessage = RpcMessage.builder()
                    .data(rpcRequest)
                    .codec(SerializationType.HESSIAN.getCode())
                    .compress(CompressType.GZIP.getCode())
                    .messageType(RpcConstants.REQUEST_TYPE)
                    .requestId(newRequestId)
                    .build();
            
            log.debug("Sending RPC message with requestId: {}", newRequestId);
                    
            channel.writeAndFlush(rpcMessage).addListener((ChannelFutureListener) future -> {
                if (!future.isSuccess()) {
                    log.error("Failed to send RPC message for requestId: {}", newRequestId, future.cause());
                    future.channel().close();
                    resultFuture.completeExceptionally(future.cause());
                } else {
                    log.debug("RPC message sent successfully for requestId: {}", newRequestId);
                }
            });

            log.debug("Waiting for response for requestId: {}", newRequestId);
            RpcResponse<Object> response = resultFuture.get(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.debug("Received response for requestId: {}", newRequestId);
            return response;
            
        } catch (Exception e) {
            log.error("RPC request failed for method: {} with requestId: {}", rpcRequest.getMethodName(), newRequestId);
            // 异常情况下清理当前请求的 future
            PENDING_FUTURES.remove(newRequestId);
            throw new RuntimeException("RPC request failed for method: " + rpcRequest.getMethodName(), e);
        } finally {
            // 恢复原始的requestId，以便重试时能够使用正确的ID
            rpcRequest.setRequestId(originalRequestId);
        }
    }

    private Channel getChannel(String ip, int port) {
        String key = ip + ":" + port;
        Channel channel = CHANNEL_CACHE.get(key);
        
        if (isChannelHealthy(channel)) {
            return channel;
        }
        
        // 创建新连接
        try {
            InetSocketAddress address = new InetSocketAddress(ip, port);
            channel = bootstrap.connect(address).sync().channel();
            
            // 连接关闭时从缓存中移除
            channel.closeFuture().addListener(future -> CHANNEL_CACHE.remove(key));
            
            CHANNEL_CACHE.put(key, channel);
            return channel;

        } catch (Exception e) {
            throw new RuntimeException("Failed to connect to " + key, e);
        }
    }
    
    private boolean isChannelHealthy(Channel channel) {
        return channel != null && channel.isActive();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        log.debug("NettyRpcClient initialized");
    }

    @Override
    public void destroy() throws Exception {
        close();
    }
    
    public void close() {
        // 关闭所有连接
        CHANNEL_CACHE.values().forEach(channel -> {
            if (channel.isActive()) {
                channel.close();
            }
        });
        CHANNEL_CACHE.clear();
        
        // 取消等待的请求
        PENDING_FUTURES.values().forEach(future -> {
            if (!future.isDone()) {
                future.completeExceptionally(new RuntimeException("Client shutting down"));
            }
        });
        PENDING_FUTURES.clear();
        
        // 关闭事件循环组
        eventLoopGroup.shutdownGracefully();
    }
}