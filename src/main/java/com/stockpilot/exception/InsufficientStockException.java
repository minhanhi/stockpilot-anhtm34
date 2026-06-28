package com.stockpilot.exception;

/**
  * Exception thrown when there is insufficient stock for a product during checkout.
  */
public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(String message) {
        super(message);
    }
}
