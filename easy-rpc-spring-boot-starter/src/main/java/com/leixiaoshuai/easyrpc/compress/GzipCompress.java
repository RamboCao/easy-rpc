package com.leixiaoshuai.easyrpc.compress;

import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * @author Caolp
 */
@Component
public class GzipCompress implements Compress {

    private static final int BUFFER_SIZE = 1024 * 4;

    @Override
    public byte[] compress(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("bytes is null or empty");
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length)) {
            GZIPOutputStream gzip = new GZIPOutputStream(out);
            gzip.write(bytes);
            gzip.flush();
            gzip.close();
            return out.toByteArray();
        }catch (Exception e) {
            throw new RuntimeException("compress exception", e);
        }
    }

    @Override
    public byte[] decompress(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("bytes is null or empty");
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             GZIPInputStream gunzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int n;
                while ((n = gunzip.read(buffer)) > -1) {
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
        }catch (Exception e){
            throw new RuntimeException("decompress exception", e);
        }
    }
}
