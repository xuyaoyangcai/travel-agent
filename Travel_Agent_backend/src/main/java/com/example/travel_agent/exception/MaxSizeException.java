package com.example.travel_agent.exception;

public class MaxSizeException extends RuntimeException {
    public MaxSizeException(String message) {
        super(message);
    }
}