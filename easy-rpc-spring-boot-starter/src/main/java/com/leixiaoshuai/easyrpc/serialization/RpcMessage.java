package com.leixiaoshuai.easyrpc.serialization;

import lombok.*;

/**
 * @author Caolp
 */
@Getter
@Setter
@Builder
@ToString
@AllArgsConstructor
@NoArgsConstructor
public class RpcMessage {

    private byte messageType;

    private byte codec;

    private byte compress;

    private String requestId;

    private Object data;

}
