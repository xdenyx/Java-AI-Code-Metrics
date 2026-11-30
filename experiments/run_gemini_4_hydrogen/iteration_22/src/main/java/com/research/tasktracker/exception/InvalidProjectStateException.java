package com.research.tasktracker.exception;

public class InvalidProjectStateException extends IllegalArgumentException {

    public InvalidProjectStateException(String message) {
        super(message);
    }
}