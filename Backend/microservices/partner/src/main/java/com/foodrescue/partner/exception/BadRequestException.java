package com.foodrescue.partner.exception;

public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) { super(message); }
}
