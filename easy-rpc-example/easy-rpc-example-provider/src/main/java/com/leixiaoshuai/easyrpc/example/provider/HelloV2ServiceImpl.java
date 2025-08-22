package com.leixiaoshuai.easyrpc.example.provider;

import com.leixiaoshuai.easyrpc.annotation.ServiceExpose;
import com.leixiaoshuai.easyrpc.example.provider.api.HelloService;
import com.leixiaoshuai.easyrpc.example.provider.api.HelloV2Service;

/**
 * Hello World
 * 服务提供者，使用@ServiceExpose注解对外暴露服务
 *
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/29
 */
@ServiceExpose(value = "helloV2ServiceImpl")
public class HelloV2ServiceImpl implements HelloV2Service {
    @Override
    public String sayHello(String name) {
        return "「来自雷小帅的问候」：hello 22222 " + name + " , 恭喜你学会了造RPC轮子！";
    }
}
