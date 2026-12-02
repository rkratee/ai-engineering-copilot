package com.kratee.copilot.document;

public class AnswerServiceBusyException extends RuntimeException {
    public AnswerServiceBusyException(String message, Throwable cause) {
        super(message, cause);
    }
}
