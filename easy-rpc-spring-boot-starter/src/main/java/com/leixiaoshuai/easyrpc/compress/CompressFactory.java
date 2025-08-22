package com.leixiaoshuai.easyrpc.compress;

import com.leixiaoshuai.easyrpc.enums.CompressType;

/**
 * 压缩器工厂类
 * @author Caolp
 */
public class CompressFactory {

    /**
     * 根据压缩类型代码获取对应的压缩器
     */
    public static Compress getCompress(byte compressType) {
        if (compressType == CompressType.GZIP.getCode()) {
            return new GzipCompress();
        }
        throw new IllegalArgumentException("Unsupported compress type: " + compressType);
    }
    
    /**
     * 根据压缩类型名称获取对应的压缩器
     */
    public static Compress getCompress(String compressName) {
        if ("gzip".equalsIgnoreCase(compressName)) {
            return new GzipCompress();
        }
        throw new IllegalArgumentException("Unsupported compress type: " + compressName);
    }
}
