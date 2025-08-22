package com.leixiaoshuai.easyrpc.server.network;

import com.leixiaoshuai.easyrpc.codec.RpcMessageDecoder;
import com.leixiaoshuai.easyrpc.codec.RpcMessageEncoder;
import com.leixiaoshuai.easyrpc.compress.Compress;
import com.leixiaoshuai.easyrpc.property.RpcProperties;
import com.leixiaoshuai.easyrpc.serialization.Serializer;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/26
 */
@Slf4j
@Component
public class NettyRpcServer implements RpcServer, InitializingBean, DisposableBean {

    private final int port;
    private final NettyRpcServerHandler nettyRpcServerHandler;
    private final Serializer serializer;
    private final Compress compress;
    
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel channel;
    private ExecutorService serverExecutor;

    @Autowired
    public NettyRpcServer(RpcProperties rpcProperties, Serializer serializer, Compress compress, NettyRpcServerHandler nettyRpcServerHandler) {
        this.port = rpcProperties.getExposePort();
        this.nettyRpcServerHandler = nettyRpcServerHandler;
        this.serializer = serializer;
        this.compress = compress;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        // Spring容器初始化完成后自动启动服务器
        startServer();
    }

    @Override
    public void destroy() throws Exception {
        // Spring容器销毁时自动停止服务器
        stop();
    }

    @Override
    public void start() {
        // 保持原有接口兼容性
        if (channel == null || !channel.isActive()) {
            startServer();
        }
    }

    private void startServer() {
        if (serverExecutor == null) {
            serverExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "netty-rpc-server");
                thread.setDaemon(false);
                return thread;
            });
        }

        serverExecutor.submit(() -> {
            try {
                String host = InetAddress.getLocalHost().getHostAddress();
                // 创建两个线程组
                bossGroup = new NioEventLoopGroup(1);
                workerGroup = new NioEventLoopGroup();

                // 创建服务端的启动对象
                ServerBootstrap serverBootstrap = new ServerBootstrap()
                        // 设置两个线程组
                        .group(bossGroup, workerGroup)
                        // 设置服务端通道实现类型
                        .channel(NioServerSocketChannel.class)
                        // 服务端用于接收进来的连接，也就是boosGroup线程, 线程队列大小
                        .option(ChannelOption.SO_BACKLOG, 100)
                        .childOption(ChannelOption.SO_KEEPALIVE, true)
                        // child 通道，worker 线程处理器
                        .childHandler(new ChannelInitializer<SocketChannel>() {
                            // 给 pipeline 管道设置自定义的处理器
                            @Override
                            public void initChannel(SocketChannel channel) {
                                ChannelPipeline pipeline = channel.pipeline();
                                // 30 秒之内没有收到客户端请求的话就关闭连接
                                // 读空闲超时改为90秒，给客户端20秒心跳留足够时间
                                pipeline.addLast(new IdleStateHandler(90, 0, 0, TimeUnit.SECONDS));
                                // 为每个连接创建新的编解码器实例
                                pipeline.addLast(new RpcMessageDecoder(serializer, compress));
                                pipeline.addLast(new RpcMessageEncoder(serializer, compress));
                                pipeline.addLast(nettyRpcServerHandler);
                            }
                        });

                // 绑定端口号，同步启动服务
                ChannelFuture channelFuture = serverBootstrap.bind(host, port).sync();
                log.info("[easy-rpc] Rpc Server started on {}:{}", host, port);
                
                // 保存channel引用
                channel = channelFuture.channel();
                
                // 等待服务器关闭
                channel.closeFuture().sync();
            } catch (Exception e) {
                log.error("[easy-rpc] Server startup failed", e);
                throw new RuntimeException("Failed to start RPC server", e);
            } finally {
                shutdownGracefully();
            }
        });
        
        // 等待服务器启动完成
        int maxWaitTime = 30000;
        int waitTime = 0;
        while ((channel == null || !channel.isActive()) && waitTime < maxWaitTime) {
            try {
                Thread.sleep(100);
                waitTime += 100;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Server startup interrupted", e);
            }
        }
        
        if (channel == null || !channel.isActive()) {
            throw new RuntimeException("Server failed to start within timeout period");
        }
    }

    @Override
    public void stop() {
        if (channel != null && channel.isActive()) {
            channel.close();
        }
        shutdownGracefully();
    }

    private void shutdownGracefully() {
        try {
            if (bossGroup != null && !bossGroup.isShutdown()) {
                bossGroup.shutdownGracefully().sync();
            }
            if (workerGroup != null && !workerGroup.isShutdown()) {
                workerGroup.shutdownGracefully().sync();
            }
            if (serverExecutor != null && !serverExecutor.isShutdown()) {
                serverExecutor.shutdown();
            }
            log.info("[easy-rpc] Rpc Server stopped gracefully");
        } catch (Exception e) {
            log.warn("[easy-rpc] Error during server shutdown", e);
        }
    }

    public boolean isRunning() {
        return channel != null && channel.isActive();
    }
}
