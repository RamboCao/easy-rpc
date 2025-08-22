package com.leixiaoshuai.easyrpc.codec;

import com.leixiaoshuai.easyrpc.compress.Compress;
import com.leixiaoshuai.easyrpc.compress.CompressFactory;
import com.leixiaoshuai.easyrpc.enums.SerializationType;
import com.leixiaoshuai.easyrpc.serialization.*;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * @author Caolp
 */
@Slf4j
@Getter
public class RpcMessageDecoder extends LengthFieldBasedFrameDecoder {

    private Serializer serializer;
    private Compress compress;

    /**
     * lengthFieldOffset: magic code is 4B, and version is 1B, and then full length. so value is 5
     * lengthFieldLength: full length is 4B. so value is 4
     * lengthAdjustment: full length is the length from messageType to end, 
     *                   messageType starts at offset 9, lengthField ends at offset 9,
     *                   so adjustment = 9 - 9 = 0. But fullLength includes messageType,
     *                   while lengthField expects length after lengthField, so adjustment = 9 - (5 + 4) = 0
     * initialBytesToStrip: we will check magic code and version manually, so do not strip any bytes. so values is 0
     */
    public RpcMessageDecoder(Serializer serializer, Compress compress) {

        this(RpcConstants.MAX_FRAME_LENGTH, 5, 4, 0, 0);
        this.serializer = serializer;
        this.compress = compress;
    }

    public RpcMessageDecoder(int maxFrameLength, int lengthFieldOffset, int lengthFieldLength) {
        super(maxFrameLength, lengthFieldOffset, lengthFieldLength);
    }

    public RpcMessageDecoder(int maxFrameLength, int lengthFieldOffset, int lengthFieldLength, int lengthAdjustment, int initialBytesToStrip) {
        super(maxFrameLength, lengthFieldOffset, lengthFieldLength, lengthAdjustment, initialBytesToStrip);
    }

    public RpcMessageDecoder(int maxFrameLength, int lengthFieldOffset, int lengthFieldLength, int lengthAdjustment, int initialBytesToStrip, boolean failFast) {
        super(maxFrameLength, lengthFieldOffset, lengthFieldLength, lengthAdjustment, initialBytesToStrip, failFast);
    }

    public RpcMessageDecoder(ByteOrder byteOrder, int maxFrameLength, int lengthFieldOffset, int lengthFieldLength, int lengthAdjustment, int initialBytesToStrip, boolean failFast) {
        super(byteOrder, maxFrameLength, lengthFieldOffset, lengthFieldLength, lengthAdjustment, initialBytesToStrip, failFast);
    }

    @Override
    protected Object decode(ChannelHandlerContext ctx, ByteBuf in) throws Exception {
        log.info("Decoding message from channel: {}", ctx.channel().remoteAddress());
        log.debug("RpcMessageDecoder.decode called, readable bytes: {}", in.readableBytes());
        
        // 如果数据不够，先显示当前内容
        if (in.readableBytes() < 9) {
            log.debug("Not enough data for header, readable: {}, need at least 9 bytes", in.readableBytes());
            return null;
        }
        
        // 显示前面的字节内容来调试
        byte[] preview = new byte[Math.min(20, in.readableBytes())];
        in.getBytes(in.readerIndex(), preview);
        log.warn("Input buffer preview (first {} bytes): {}", preview.length, Arrays.toString(preview));
        
        Object decode = super.decode(ctx, in);
        log.debug("super.decode returned: {}", decode != null ? decode.getClass().getSimpleName() : "null");
        
        // 临时：如果父类解码器返回null，我们尝试手动解码来调试
        if (decode == null && in.readableBytes() >= 13) {
            log.warn("super.decode returned null but we have enough bytes, trying manual decode for debugging");
            int savedReaderIndex = in.readerIndex();
            try {
                // 检查魔数
                byte[] magicCheck = new byte[4];
                in.readBytes(magicCheck);
                log.warn("Manual check - Magic number: {}", Arrays.toString(magicCheck));
                
                // 检查版本
                byte versionCheck = in.readByte();
                log.warn("Manual check - Version: {}", versionCheck);
                
                // 检查长度字段
                int fullLengthCheck = in.readInt();
                log.warn("Manual check - Full length: {}", fullLengthCheck);
                
                log.warn("Manual decode completed successfully - this suggests LengthFieldBasedFrameDecoder configuration issue");
            } catch (Exception e) {
                log.error("Manual decode check failed", e);
            } finally {
                // 总是恢复读指针
                in.readerIndex(savedReaderIndex);
            }
        }
        
        if (decode instanceof ByteBuf){
            ByteBuf frame = (ByteBuf) decode;
            log.debug("Decoding frame with readable bytes: {}", frame.readableBytes());
            if (frame.readableBytes() >= RpcConstants.TOTAL_LENGTH) {
                try {
                    Object result = decodeFrame(frame);
                    log.debug("Successfully decoded frame, result type: {}", result != null ? result.getClass().getSimpleName() : "null");
                    return result;
                } catch (Exception e) {
                    log.error("Decode frame error!", e);
                    throw e;
                } finally {
                    frame.release();
                }
            } else {
                log.debug("Frame too small, readableBytes: {}, required: {}", frame.readableBytes(), RpcConstants.TOTAL_LENGTH);
                frame.release();
            }
        } else if (decode == null) {
            log.debug("super.decode returned null - not enough data yet");
        }
        return decode;
    }

    private Object decodeFrame(ByteBuf in) {
        log.debug("Starting decodeFrame, readable bytes: {}", in.readableBytes());

        checkMagicNumber(in);
        log.debug("Magic number check passed");
        
        checkVersion(in);
        log.debug("Version check passed");
        
        int fullLength = in.readInt();
        log.debug("Full length: {}", fullLength);
        
        // build RpcMessage object
        byte messageType = in.readByte();
        byte codecType = in.readByte();
        byte compressType = in.readByte();
        log.debug("Message type: {}, codec: {}", messageType, codecType);
        log.debug("Message compress: {}", compressType);
        
        // 读取 requestId 字符串
        int requestIdLength = in.readInt();
        log.debug("RequestId length: {}", requestIdLength);
        
        if (requestIdLength < 0 || requestIdLength > 1000) {
            log.error("Invalid requestId length: {}", requestIdLength);
            throw new RuntimeException("Invalid requestId length: " + requestIdLength);
        }
        
        byte[] requestIdBytes = new byte[requestIdLength];
        in.readBytes(requestIdBytes);
        String requestId = new String(requestIdBytes, StandardCharsets.UTF_8);
        log.debug("RequestId: {}", requestId);

        RpcMessage rpcMessage = RpcMessage.builder()
                .codec(codecType)
                .requestId(requestId)
                .messageType(messageType).build();


        // fullLength 是从 messageType 开始到消息结尾的长度
        // 已经读取的部分：messageType(1) + codecType(1) + compressType(1) + requestIdLength(4) + requestId(requestIdLength)
        int readLength = 1 + 1 + 1 + 4 + requestIdLength;
        int bodyLength = fullLength - readLength;

        if (bodyLength > 0) {
            byte[] bs = new byte[bodyLength];
            in.readBytes(bs);
            log.debug("Read body bytes, length: {}, first 10 bytes: {}", bodyLength, 
                java.util.Arrays.toString(java.util.Arrays.copyOf(bs, Math.min(10, bs.length))));
            
            // 根据消息中的压缩类型选择正确的解压器
            try {
                Compress messageCompress = CompressFactory.getCompress(compressType);
                bs = messageCompress.decompress(bs);
                log.debug("Decompressed bytes, length: {}, first 10 bytes: {}", bs.length,
                    java.util.Arrays.toString(java.util.Arrays.copyOf(bs, Math.min(10, bs.length))));
            } catch (Exception e) {
                log.error("Decompression failed for compress type: {}", compressType, e);
                throw e;
            }
            
            // deserialize the object
            String codecName = SerializationType.getName(rpcMessage.getCodec());
            log.debug("Using codec: {}, compress type: {}", codecName, compressType);
            
            try {
                if (messageType == RpcConstants.REQUEST_TYPE) {
                    RpcRequest tmpValue = serializer.deserialize(bs, RpcRequest.class);
                    log.debug("Deserialized RpcRequest: {}", tmpValue != null ? tmpValue.toString() : "null");
                    rpcMessage.setData(tmpValue);
                } else {
                    RpcResponse tmpValue = serializer.deserialize(bs, RpcResponse.class);
                    log.debug("Deserialized RpcResponse: {}", tmpValue != null ? tmpValue.toString() : "null");
                    rpcMessage.setData(tmpValue);
                }
            } catch (Exception e) {
                log.error("Deserialization failed for codec: {}", codecName, e);
                throw e;
            }
        } else {
            log.warn("Body length is 0, no data to decode. fullLength: {}, readLength: {}", 
                fullLength, 1 + 1 + 1 + 4 + requestIdLength);
        }
        return rpcMessage;
    }

    private void checkMagicNumber(ByteBuf in){
        int len = RpcConstants.MAGIC_NUMBER.length;
        byte[] tmp = new byte[len];
        in.readBytes(tmp);
        log.debug("Read magic number: {}, expected: {}", 
            Arrays.toString(tmp), Arrays.toString(RpcConstants.MAGIC_NUMBER));
        for (int i = 0; i < len; i++) {
            if (tmp[i] != RpcConstants.MAGIC_NUMBER[i]) {
                log.error("Invalid magic number at position {}: got {}", i, tmp[i]);
                log.error("expect number {}", RpcConstants.MAGIC_NUMBER[i]);
                throw new IllegalArgumentException("Invalid magic number!" + Arrays.toString(tmp));
            }
        }
    }

    private void checkVersion(ByteBuf in) {
        // read the version and compare
        byte version = in.readByte();
        log.debug("Read version: {}, expected: {}", version, RpcConstants.VERSION);
        if (version != RpcConstants.VERSION) {
            log.error("Version mismatch: got {}, expected {}", version, RpcConstants.VERSION);
            throw new RuntimeException("version isn't compatible" + version);
        }
    }
}
