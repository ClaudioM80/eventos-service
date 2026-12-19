package com.duoc.consumidor.exception;

public class S3BucketNotFoundException extends RuntimeException {
    public S3BucketNotFoundException(String bucketName, Throwable cause) {
        super("No se encontró el bucket: " + bucketName, cause);
    }
}