package com.leixiaoshuai.easyrpc.codec;

import com.leixiaoshuai.easyrpc.compress.Compress;
import com.leixiaoshuai.easyrpc.compress.CompressFactory;
import com.leixiaoshuai.easyrpc.enums.CompressType;
import com.leixiaoshuai.easyrpc.serialization.RpcConstants;
import com.leixiaoshuai.easyrpc.serialization.RpcMessage;
import com.leixiaoshuai.easyrpc.serialization.Serializer;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.nio.charset.StandardCharsets;


/**
 *
 * /**
 *  * <p>
 *  * custom protocol decoder
 *  * <p>
 *  * <pre>
 *  *   0     1     2     3     4        5     6     7     8         9          10      11     12  13  14   15 16
 *  *   +-----+-----+-----+-----+--------+----+----+----+------+-----------+-------+----- --+-----+-----+-------+
 *  *   |   magic   code        |version | full length         | messageType| codec|compress|    RequestId       |
 *  *   +-----------------------+--------+---------------------+-----------+-----------+-----------+------------+
 *  *   |                                                                                                       |
 *  *   |                                         body                                                          |
 *  *   |                                                                                                       |
 *  *   |                                        ... ...                                                        |
 *  *   +-------------------------------------------------------------------------------------------------------+
 *  * 4B  magic code（魔法数）   1B version（版本）   4B full length（消息长度）    1B messageType（消息类型）
 *  * 1B compress（压缩类型） 1B codec（序列化类型）    4B  requestId（请求的Id）
 *  * body（object类型数据）
 *  * </pre>
 *
 * @author Caolp
 */
@Slf4j
@Getter
public class RpcMessageEncoder extends MessageToByteEncoder<RpcMessage> {

    private final Serializer serializer;
    private final Compress compress;

    public RpcMessageEncoder(Serializer serializer, Compress compress) {
        this.serializer = serializer;
        this.compress = compress;
    }

    private static final AtomicInteger ATOMIC_INTEGER = new AtomicInteger(0);

    @Override
    protected void encode(ChannelHandlerContext channelHandlerContext, RpcMessage rpcMessage, ByteBuf out) throws Exception {
        try {
            out.writeBytes(RpcConstants.MAGIC_NUMBER);
            out.writeByte(RpcConstants.VERSION);
            
            // 记录长度字段的位置
            int lengthFieldIndex = out.writerIndex();
            out.writerIndex(out.writerIndex() + 4); // 先跳过长度字段

            byte messageType = rpcMessage.getMessageType();
            out.writeByte(messageType);
            out.writeByte(rpcMessage.getCodec());
            out.writeByte(rpcMessage.getCompress());
            
            // requestId - 写入字符串长度和字符串内容
            String requestId = rpcMessage.getRequestId();
            if (requestId == null) {
                requestId = String.valueOf(ATOMIC_INTEGER.getAndIncrement());
            }
            byte[] requestIdBytes = requestId.getBytes(StandardCharsets.UTF_8);
            out.writeInt(requestIdBytes.length);
            out.writeBytes(requestIdBytes);

            // 序列化和压缩消息体
            Object data = rpcMessage.getData();
            log.debug("Encoding data: {}", data != null ? data.toString() : "null");
            
            if (data == null) {
                log.warn("Message data is null, cannot encode");
                return;
            }
            
            byte[] serializedData = serializer.serialize(data);
            log.debug("Serialized data length: {}, first 10 bytes: {}", serializedData.length,
                java.util.Arrays.toString(java.util.Arrays.copyOf(serializedData, Math.min(10, serializedData.length))));
            
            // 获取正确的压缩器
            Compress messageCompress = CompressFactory.getCompress(rpcMessage.getCompress());
            byte[] body = messageCompress.compress(serializedData);
            log.debug("Compressed data length: {}, compress type: {}", body.length, rpcMessage.getCompress());

            // 写入消息体
            if (body != null){
                out.writeBytes(body);
            }
            
            // 计算从messageType开始到结尾的长度并回填长度字段
            // fullLength = messageType(1) + codec(1) + compress(1) + requestIdLength(4) + requestId字节长度 + body长度
            int fullLength = 1 + 1 + 1 + 4 + requestIdBytes.length + (body != null ? body.length : 0);
            int currentIndex = out.writerIndex();
            out.writerIndex(lengthFieldIndex);
            out.writeInt(fullLength);
            out.writerIndex(currentIndex);
            
        }catch (Exception e){
            log.error("encode request error", e);
        }

    }
}
