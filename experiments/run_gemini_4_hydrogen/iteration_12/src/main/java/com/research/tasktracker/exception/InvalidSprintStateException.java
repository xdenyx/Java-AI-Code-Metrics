package com.research.tasktracker.exception;

public class InvalidSprintStateException extends IllegalArgumentException {

    public InvalidSprintStateException(String message) {
        super(message);
    }
}