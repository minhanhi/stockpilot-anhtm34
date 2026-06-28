package com.stockpilot.exception;

/**
  * Exception thrown when a product is not found in the database.
  */
public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(String message) {
        super(message);
    }
}
