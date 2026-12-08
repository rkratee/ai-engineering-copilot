package com.kratee.copilot.document;

public class EmbeddingBusyException extends RuntimeException {
    public EmbeddingBusyException(String message, Throwable cause) {
        super(message, cause);
    }
}
