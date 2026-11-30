package com.research.tasktracker.exception;

public class StorageQuotaExceededException extends IllegalArgumentException {

    public StorageQuotaExceededException(String message) {
        super(message);
    }
}
