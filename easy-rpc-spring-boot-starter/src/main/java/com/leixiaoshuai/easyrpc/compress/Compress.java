package com.leixiaoshuai.easyrpc.compress;

/**
 * @author Caolp
 */
public interface Compress {

    byte[] compress(byte[] bytes);

    byte[] decompress(byte[] bytes);

}
