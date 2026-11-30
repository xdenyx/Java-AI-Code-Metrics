package com.research.tasktracker.exception;

public class CircularDependencyException extends IllegalArgumentException {

    public CircularDependencyException(String message) {
        super(message);
    }
}
