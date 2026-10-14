package com.example.leaveflow.exception;

public class OverlappingLeaveRequestException extends RuntimeException {
    public OverlappingLeaveRequestException(String message) {
        super(message);
    }
}
