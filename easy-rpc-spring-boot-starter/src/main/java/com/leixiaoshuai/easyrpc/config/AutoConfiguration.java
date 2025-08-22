package com.leixiaoshuai.easyrpc.config;

import com.leixiaoshuai.easyrpc.client.discovery.NacosServiceDiscovery;
import com.leixiaoshuai.easyrpc.client.discovery.ServiceDiscovery;
import com.leixiaoshuai.easyrpc.client.discovery.ZookeeperServiceDiscovery;
import com.leixiaoshuai.easyrpc.codec.RpcMessageDecoder;
import com.leixiaoshuai.easyrpc.codec.RpcMessageEncoder;
import com.leixiaoshuai.easyrpc.compress.Compress;
import com.leixiaoshuai.easyrpc.compress.GzipCompress;
import com.leixiaoshuai.easyrpc.exception.SerializeException;
import com.leixiaoshuai.easyrpc.property.RpcProperties;
import com.leixiaoshuai.easyrpc.serialization.Serializer;
import com.leixiaoshuai.easyrpc.serialization.hession.HessianSerializer;
import com.leixiaoshuai.easyrpc.serialization.kyro.KryoSerializer;
import com.leixiaoshuai.easyrpc.serialization.protostuff.ProtostuffSerializer;
import com.leixiaoshuai.easyrpc.server.registry.DefaultServiceRegistry;
import com.leixiaoshuai.easyrpc.server.registry.NacosServiceRegistry;
import com.leixiaoshuai.easyrpc.server.registry.ServiceRegistry;
import com.leixiaoshuai.easyrpc.server.registry.ZookeeperServiceRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/28
 */
@Configuration
@Slf4j
@ComponentScan(basePackages = "com.leixiaoshuai.easyrpc")
@EnableConfigurationProperties(RpcProperties.class)
public class AutoConfiguration {

    // 压缩器
    @Bean
    public Compress compress(RpcProperties rpcProperties) {
        if ("gzip".equalsIgnoreCase(rpcProperties.getCompress())) {
            return new GzipCompress();
        }
        throw new IllegalStateException("not right compress found");
    }

    // 序列化器
    @Bean
    public Serializer serializer(RpcProperties rpcProperties) {
        if ("hessian".equalsIgnoreCase(rpcProperties.getProtocol())) {
            return new HessianSerializer();
        } else if ("kryo".equalsIgnoreCase(rpcProperties.getProtocol())) {
            return new KryoSerializer();
        } else if ("protostuff".equalsIgnoreCase(rpcProperties.getProtocol())) {
            return new ProtostuffSerializer();
        }
        throw new SerializeException("not right serializer found!");
    }

    // 服务注册中心
    @Bean
    public ServiceRegistry serviceRegistry(RpcProperties rpcProperties) {
        final String register = rpcProperties.getRegister();
        if ("nacos".equalsIgnoreCase(register)) {
            log.info("Nacos register active.");
            return new NacosServiceRegistry(rpcProperties.getRegisterAddress());
        } else if ("zookeeper".equalsIgnoreCase(rpcProperties.getRegister())) {
            log.info("zookeeper register active.");
            return new ZookeeperServiceRegistry(rpcProperties.getRegisterAddress());
        } else {
            log.info("Default register active.");
            return new DefaultServiceRegistry();
        }
    }

    // 服务发现
    @Bean
    public ServiceDiscovery serviceDiscovery(RpcProperties rpcProperties) {
        final String register = rpcProperties.getRegister();
        if ("nacos".equalsIgnoreCase(register)) {
            log.info("Nacos Discovery active.");
            return new NacosServiceDiscovery(rpcProperties.getRegisterAddress());
        } else if ("zookeeper".equalsIgnoreCase(rpcProperties.getRegister())) {
            log.info("zookeeper Discovery active.");
            return new ZookeeperServiceDiscovery(rpcProperties.getRegisterAddress());
        }
        return null;
    }
}
