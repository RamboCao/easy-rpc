package com.leixiaoshuai.consumer.service;

import com.google.common.util.concurrent.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;

/**
 * Guava RateLimiter 使用示例
 * 这是 Google 提供的开箱即用限流器，非常简单易用
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
@Slf4j
@Service
public class GuavaRateLimiterExample {

    // 每秒允许10个请求
    private RateLimiter rateLimiter;
    
    // 每秒允许5个请求的严格限流器
    private RateLimiter strictRateLimiter;

    @PostConstruct
    public void init() {
        // 创建限流器 - 每秒10个令牌
        rateLimiter = RateLimiter.create(10.0);
        
        // 创建严格限流器 - 每秒5个令牌
        strictRateLimiter = RateLimiter.create(5.0);
    }

    /**
     * 使用限流器 - 阻塞等待
     */
    public String processWithRateLimit(String request) {
        // 获取令牌，如果没有令牌会阻塞等待
        double waitTime = rateLimiter.acquire();
        log.info("请求处理，等待时间: {}秒", waitTime);
        
        // 处理请求
        return "处理完成: " + request;
    }

    /**
     * 使用限流器 - 非阻塞，超时返回
     */
    public String processWithTimeout(String request) {
        // 尝试在1秒内获取令牌
        if (rateLimiter.tryAcquire(1, TimeUnit.SECONDS)) {
            log.info("获取令牌成功，处理请求: {}", request);
            return "处理完成: " + request;
        } else {
            log.warn("获取令牌超时，拒绝请求: {}", request);
            return "系统繁忙，请稍后重试";
        }
    }

    /**
     * 立即检查是否有令牌
     */
    public String processIfAvailable(String request) {
        // 立即检查，不等待
        if (rateLimiter.tryAcquire()) {
            log.info("立即获取令牌成功: {}", request);
            return "处理完成: " + request;
        } else {
            log.warn("当前无可用令牌: {}", request);
            return "当前系统繁忙，请稍后重试";
        }
    }

    /**
     * 批量获取令牌
     */
    public String processBatch(String request, int batchSize) {
        // 获取多个令牌
        double waitTime = rateLimiter.acquire(batchSize);
        log.info("批量处理 {} 个请求，等待时间: {}秒", batchSize, waitTime);
        
        return String.format("批量处理完成: %s (数量: %d)", request, batchSize);
    }

    /**
     * 动态调整限流速率
     */
    public void adjustRate(double newRate) {
        rateLimiter.setRate(newRate);
        log.info("限流速率已调整为: {} 请求/秒", newRate);
    }

    /**
     * 获取当前限流速率
     */
    public double getCurrentRate() {
        return rateLimiter.getRate();
    }

    /**
     * 严格限流示例
     */
    public String strictRateLimit(String request) {
        if (strictRateLimiter.tryAcquire()) {
            return "严格限流处理: " + request;
        } else {
            return "严格限流拒绝: " + request;
        }
    }
}



