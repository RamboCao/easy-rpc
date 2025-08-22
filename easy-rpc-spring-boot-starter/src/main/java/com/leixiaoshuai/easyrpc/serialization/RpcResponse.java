package com.leixiaoshuai.easyrpc.serialization;

import lombok.Data;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * @author 雷小帅（公众号：爱笑的架构师）
 * @since 2021/11/26
 */
@Data
public class RpcResponse<T> implements Serializable {
    private String requestId;
    private Integer code;
    // 调用成功或失败
    private String status;
    // 返回值对象
    private T retValue;
    private Map<String, String> headers = new HashMap<>();
    // 如果失败，返回异常对象
    private Exception exception;

    private String message;

    public static <T> RpcResponse<T> success(T data, String requestId) {
        RpcResponse<T> response = new RpcResponse<>();
        response.setRequestId(requestId);
        response.setCode(200);
        response.setStatus("200");
        response.setMessage("The remote call is successful");
        if (null != data) {
            response.setRetValue(data);
        }
        return response;
    }

    public static <T> RpcResponse<T> fail() {
        RpcResponse<T> response = new RpcResponse<>();
        response.setCode(500);
        response.setStatus("500");
        response.setMessage("The remote call failed");
        return response;
    }
}
