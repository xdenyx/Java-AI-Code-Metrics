package com.research.tasktracker.exception;

public class InvalidWorkflowTransitionException extends IllegalArgumentException {

    public InvalidWorkflowTransitionException(String message) {
        super(message);
    }
}