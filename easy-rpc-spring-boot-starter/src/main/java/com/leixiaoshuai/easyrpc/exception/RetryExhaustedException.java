package com.leixiaoshuai.easyrpc.exception;

/**
 * 重试耗尽异常
 * 当重试次数达到上限仍然失败时抛出
 * 
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2024/01/01
 */
public class RetryExhaustedException extends RuntimeException {
    
    private final String serviceName;
    private final int maxAttempts;
    private final int actualAttempts;
    private final long totalDuration;
    private final Throwable lastException;
    
    public RetryExhaustedException(String serviceName, int maxAttempts, int actualAttempts, 
                                 long totalDuration, Throwable lastException) {
        super(String.format("Retry exhausted for service [%s]: attempted %d/%d times over %dms, last error: %s", 
                serviceName, actualAttempts, maxAttempts, totalDuration, 
                lastException != null ? lastException.getMessage() : "unknown"));
        this.serviceName = serviceName;
        this.maxAttempts = maxAttempts;
        this.actualAttempts = actualAttempts;
        this.totalDuration = totalDuration;
        this.lastException = lastException;
    }
    
    public RetryExhaustedException(String serviceName, int maxAttempts, String message, Throwable cause) {
        super(message, cause);
        this.serviceName = serviceName;
        this.maxAttempts = maxAttempts;
        this.actualAttempts = maxAttempts;
        this.totalDuration = -1;
        this.lastException = cause;
    }
    
    public String getServiceName() {
        return serviceName;
    }
    
    public int getMaxAttempts() {
        return maxAttempts;
    }
    
    public int getActualAttempts() {
        return actualAttempts;
    }
    
    public long getTotalDuration() {
        return totalDuration;
    }
    
    public Throwable getLastException() {
        return lastException;
    }
    
    /**
     * 获取人性化的错误描述
     */
    public String getFriendlyMessage() {
        String baseMessage = String.format("服务 [%s] 重试失败，已尝试 %d 次", serviceName, actualAttempts);
        
        if (totalDuration > 0) {
            baseMessage += String.format("，总耗时 %dms", totalDuration);
        }
        
        if (lastException != null) {
            baseMessage += String.format("，最后错误: %s", lastException.getMessage());
        }
        
        return baseMessage;
    }
    
    /**
     * 获取根本原因异常
     */
    public Throwable getRootCause() {
        Throwable cause = lastException;
        while (cause != null && cause.getCause() != null && cause != cause.getCause()) {
            cause = cause.getCause();
        }
        return cause;
    }
    
    /**
     * 获取根本原因异常的类型
     */
    public String getRootCauseType() {
        Throwable rootCause = getRootCause();
        return rootCause != null ? rootCause.getClass().getSimpleName() : "unknown";
    }
}
